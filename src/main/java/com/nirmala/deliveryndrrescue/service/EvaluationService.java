
package com.nirmala.deliveryndrrescue.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.nirmala.deliveryndrrescue.NdrEvent;
import com.nirmala.deliveryndrrescue.repository.NdrEventRepository;
import com.nirmala.deliveryndrrescue.repository.NdrConversationRepository;
import com.nirmala.deliveryndrrescue.tms.TmsNdrClient;

@Service
public class EvaluationService {

    private final TmsNdrClient tmsClient;
    private final NdrEventRepository ndrEventRepository;
    private final NdrConversationRepository conversationRepository;
    private final NdrConversationService conversationService;
    private final Day4WorkflowService workflowService;

    // In-memory state: lost on restart, so the conversation must be started again.
    private final Map<Long, Context> contexts = new ConcurrentHashMap<>();

    private static final class Context {
        String apiKey;
        String city;
        Pending pending;
        boolean resolved;
        String line1;
        String pincode;
    }

    private record Pending(String key, String outcome, TmsWrite write) {}

    @FunctionalInterface
    private interface TmsWrite {
        void run(String idempotencyKey) throws Exception;
    }

    public EvaluationService(
            TmsNdrClient tmsClient,
            NdrEventRepository ndrEventRepository,
            NdrConversationRepository conversationRepository,
            NdrConversationService conversationService,
            Day4WorkflowService workflowService) {

        this.tmsClient = tmsClient;
        this.ndrEventRepository = ndrEventRepository;
        this.conversationRepository = conversationRepository;
        this.conversationService = conversationService;
        this.workflowService = workflowService;
    }

    public StartResponse start(String awb, String apiKey) throws Exception {

        var response = tmsClient.getNdrByAwb(awb, apiKey);
        var root = response.path("data");

        if (root.isMissingNode() || root.isNull()) {
            root = response;
        }

        if (root.isArray()) {
            if (root.isEmpty()) {
                throw new IllegalArgumentException("No NDR found for AWB");
            }
            root = root.get(0);
        }

        NdrEvent event = ndrEventRepository.findByAwb(awb).orElse(null);

        if (event == null) {
            event = new NdrEvent();
            event.setAwb(awb);
            event.setNdrId(root.path("ndr_id").asText(
                    root.path("id").asText(awb)));
        }

        event.setBrand(root.path("brand").asText(""));
        event.setReasonCode(root.path("reason_code").asText(""));
        event.setCourierRemark(root.path("courier_remark").asText(""));
        event.setAttemptNo(root.path("attempt_no").asInt(1));
        event.setPaymentMode(root.path("payment_mode").asText(""));
        event.setCodAmount(root.path("cod_amount").asDouble());

        ndrEventRepository.save(event);

        String language = root.path("customer")
                .path("preferred_language").asText("en");
        if (!List.of("hi", "hinglish", "ta").contains(language)) {
            language = "en";
        }

        var conversation = conversationService.createConversation(
                event.getNdrId(), language);

        // A fresh evaluation run reopens an old chat, but never an opted-out one.
        if (!conversation.isOptedOut()) {
            conversation.setStatus("ACTIVE");
            conversation.setLanguage(language);
            conversation.setReminderSent(false);
            conversationRepository.save(conversation);
        }

        Context context = new Context();
        context.apiKey = apiKey;
        context.city = root.path("address").path("city").asText("");
        context.line1 = root.path("address").path("line1").asText("");
        context.pincode = root.path("address").path("pincode").asText("");
        contexts.put(conversation.getId(), context);

        String greeting = conversation.isOptedOut()
                ? say(language, "optedOut")
                : say(language, greetingKey(event.getReasonCode()));

        conversationService.saveBotMessage(event.getNdrId(), greeting);
        conversationService.addTimeline(event.getNdrId(),
                "CONTACTED", event.getReasonCode());

        return new StartResponse(
                conversation.getId(),
                List.of(new MessageText(greeting)));
    }

    public MessageResponse message(Long id, String text) throws Exception {

        var conversation = conversationRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        Context context = contexts.get(id);

        if (context == null) {
            throw new IllegalArgumentException(
                    "Session expired. Please start a new conversation.");
        }

        String ndrId = conversation.getNdrId();

        NdrEvent event = ndrEventRepository.findByNdrId(ndrId)
                .orElseThrow(() ->
                        new IllegalArgumentException("NDR event not found"));

        String raw = text.trim();
        String norm = normalise(raw);
        String lang = detectLanguage(raw, norm, conversation.getLanguage());

        // Saves the message and applies the STOP, abuse and takeover checks
        // BEFORE anything is written to the TMS.
        String state = conversationService.saveCustomerMessage(ndrId, raw, null);

        if ("OPTED_OUT".equals(state)) {
            context.pending = null;
            workflowService.optOutShipment(event.getAwb(),
                    key(event.getAwb(), "opt-out"), context.apiKey);
            conversationService.addTimeline(ndrId, "OPTED_OUT", "Customer sent STOP");
            return reply(say(lang, "optedOut"));
        }

        if ("ABUSIVE_CLOSED".equals(state)) {
            context.pending = null;
            return reply(say(lang, "abusive"));
        }

        if (!"Customer message saved successfully.".equals(state)) {
            return reply(say(lang, "closed"));
        }

        conversation = conversationRepository.findById(id).orElseThrow();
        conversation.setLanguage(lang);
        conversationRepository.save(conversation);

        String answer = respond(context, event, raw, norm, lang);
        conversationService.saveBotMessage(ndrId, answer);

        return reply(answer);
    }

    private String respond(Context context, NdrEvent event,
            String raw, String norm, String lang) throws Exception {

        if (context.resolved) {
            return say(lang, "already");
        }

        if (context.pending != null && isYes(norm)) {
            try {
                context.pending.write().run(context.pending.key());
            } catch (Exception e) {
                // Pending action is kept, so a retry uses the same idempotency key.
                conversationService.addTimeline(event.getNdrId(),
                        "TMS_WRITE_FAILED", context.pending.outcome());
                return say(lang, "failed");
            }
            conversationService.addTimeline(event.getNdrId(),
                    "OUTCOME", context.pending.outcome());
            context.pending = null;
            context.resolved = true;
            return say(lang, "done");
        }

        if (context.pending != null && isNo(norm)) {
            context.pending = null;
            return say(lang, "menu");
        }

        String awb = event.getAwb();
        String apiKey = context.apiKey;

        if (has(norm, "never ordered", "nahi chahiye", "wapas le", "नहीं चाहिए", "वापस ले", "not ordered", "did not order",
                "didn t order", "not my order", "cancel", "send it back",
                "return", "order nahi kiya", "nahi mangaya",
                "नहीं मंगाया", "ऑर्डर नहीं", "ஆர்டர் செய்யவில்லை", "வேண்டாம்")) {

            context.pending = new Pending(key(awb, "rto"), "RTO_CONFIRMED",
                    k -> workflowService.requestShipmentRto(awb,
                            "Customer confirmed order return", true, k, apiKey));
            return say(lang, "confirmRto");
        }

        Matcher pin = Pattern.compile("(?<!\\d)(\\d{6})(?!\\d)").matcher(raw);

        if (pin.find()) {
            return askAddress(context, awb, raw, pin.group(1), lang);
        }

        if (NEAR.matcher(raw).find() && !context.line1.isBlank()
                && !context.pincode.isBlank()) {
            return askAddress(context, awb,
                    context.line1 + ", " + raw, context.pincode, lang);
        }

        if (has(norm, "prepaid", "pay online", "online", "upi",
                "cod not ready", "ऑनलाइन", "ஆன்லைன்")) {

            if (!"COD".equalsIgnoreCase(event.getPaymentMode())
                    || event.getCodAmount() == null
                    || event.getCodAmount() <= 0) {
                return say(lang, "notCod");
            }

            double amount = event.getCodAmount();
            String mode = event.getPaymentMode();
            context.pending = new Pending(key(awb, "prepaid"), "PREPAID_CONVERTED",
                    k -> workflowService.convertShipmentToPrepaid(
                            awb, mode, amount, k, apiKey));
            return say(lang, "confirmPrepaid");
        }

        LocalDate date = findDate(norm, raw);
        String slot = findSlot(norm);

        if (date != null && slot != null) {
            var check = workflowService.validateReschedule(date, slot);

            if (!Boolean.TRUE.equals(check.get("success"))) {
                return say(lang, "badDate");
            }

            context.pending = new Pending(
                    key(awb, "reattempt", date.toString(), slot),
                    "REATTEMPT_SCHEDULED",
                    k -> workflowService.rescheduleShipment(awb, date, slot,
                            "Customer requested reschedule", k, apiKey));

            return say(lang, "confirmSlot") + " " + date + ", "
                    + say(lang, slot) + ". " + say(lang, "yesToConfirm");
        }

        if (date != null || slot != null
                || has(norm, "reschedule", "another day")) {
            return say(lang, "askSlot");
        }

        return say(lang, "menu");
    }

    private static final Pattern NEAR = Pattern.compile(
            "(?i)(?:near|opposite|behind|landmark)\\s+([^,.|]+)|([^,.|]+?)\\s+ke\\s+(?:paas|pass|saamne)");

    // Greeting for shipments found by the TMS sync.
    public void contact(NdrEvent event) {
        var conversation = conversationService.createConversation(
                event.getNdrId(), "en");
        if (conversation.isOptedOut()) {
            return;
        }
        conversationService.saveBotMessage(event.getNdrId(),
                say("en", greetingKey(event.getReasonCode())));
        conversationService.addTimeline(event.getNdrId(),
                "CONTACTED", event.getReasonCode());
    }

    public String reminderText(String lang) {
        return say(lang, "reminder");
    }

    private String askAddress(Context context, String awb, String raw,
            String pincode, String lang) throws Exception {

        String address = raw
                .replaceAll("(?i)(\\bpin(?: ?code)?\\b|पिनकोड|பின்கோடு)\\s*:?", "")
                .replace(pincode, "")
                .replaceAll("(?i)^.*?(the address is wrong\\.?( it is)?|address galat hai\\.?|missing tha\\.?|address\\s*:)\\s*", "");

        String landmark = "";
        Matcher near = NEAR.matcher(address);

        if (near.find()) {
            landmark = (near.group(1) != null ? near.group(1) : near.group(2)).trim();
            address = address.substring(0, near.start())
                    + address.substring(near.end());
        }

        String line1 = address.replaceAll("\\s*[,|]\\s*(?=[,|.]|$)", "")
                .replaceAll("[,|.\\s]+$", "").trim();

        if (line1.isBlank() || landmark.isBlank() || context.city.isBlank()) {
            return say(lang, "askAddress");
        }

        var serviceability =
                workflowService.checkPincodeServiceability(pincode);

        if (!serviceability.path("serviceable").asBoolean(false)) {
            return say(lang, "notServiceable");
        }

        String mark = landmark;
        String city = context.city;
        String apiKey = context.apiKey;

        context.pending = new Pending(
                key(awb, "address", line1, mark, pincode),
                "ADDRESS_UPDATED",
                k -> workflowService.updateShipmentAddress(
                        awb, line1, mark, city, pincode, k, apiKey));

        return say(lang, "confirmAddress") + " " + line1 + ", " + mark + ", "
                + pincode + ". " + say(lang, "yesToConfirm");
    }

    // Same shipment + same action = same key, so a repeat cannot double-book.
    private String key(String... parts) {
        return UUID.nameUUIDFromBytes(String.join("|", parts)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    private String normalise(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim();
    }

    // Latin phrases match whole words; Hindi and Tamil allow suffixes.
    private boolean has(String norm, String... phrases) {
        String padded = " " + norm + " ";
        for (String phrase : phrases) {
            boolean latin = phrase.charAt(0) < 128;
            if (padded.contains(latin ? " " + phrase + " " : phrase)) {
                return true;
            }
        }
        return false;
    }

    private boolean isYes(String norm) {
        return !isNo(norm) && norm.split(" ").length <= 5
                && has(norm, "yes", "yeah", "ok", "okay", "correct", "confirm",
                        "haan", "han", "ha", "sahi", "aama", "sari",
                        "हाँ", "हां", "सही", "ஆம்", "ஆமா", "சரி");
    }

    private boolean isNo(String norm) {
        return has(norm, "no", "not", "nahi", "galat", "wrong", "illa",
                "नहीं", "गलत", "இல்லை", "தவறு");
    }

    private String detectLanguage(String raw, String norm, String current) {
        if (raw.codePoints().anyMatch(c -> c >= 0x0B80 && c <= 0x0BFF)) {
            return "ta";
        }
        if (raw.codePoints().anyMatch(c -> c >= 0x0900 && c <= 0x097F)) {
            return "hi";
        }
        if (has(norm, "hai", "haan", "nahi", "kal", "parso", "subah", "shaam",
                "mera", "main", "karo", "theek", "paas")) {
            return "hinglish";
        }
        // Short replies such as "ok" keep the earlier language.
        return norm.split(" ").length <= 2 && current != null ? current : "en";
    }

    private LocalDate findDate(String norm, String raw) {
        Matcher m = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b").matcher(raw);
        if (m.find()) {
            try {
                return LocalDate.parse(m.group());
            } catch (java.time.format.DateTimeParseException e) {
                return null;
            }
        }
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        if (has(norm, "day after tomorrow", "parso", "परसों", "நாளை மறுநாள்")) {
            return today.plusDays(2);
        }
        if (has(norm, "tomorrow", "kal", "naalaiku", "कल", "நாளை")) {
            return today.plusDays(1);
        }
        if (has(norm, "today", "aaj", "innaiku", "आज", "இன்று", "இன்னைக்கு")) {
            return today;
        }
        return null;
    }

    private String findSlot(String norm) {
        if (has(norm, "morning", "subah", "kaalai", "सुबह", "காலை")) return "MORNING";
        if (has(norm, "afternoon", "dopahar", "दोपहर", "மதியம்")) return "AFTERNOON";
        if (has(norm, "evening", "shaam", "sham", "शाम", "மாலை")) return "EVENING";
        return null;
    }

    private String greetingKey(String reason) {
        return switch (reason == null ? "" : reason) {
            case "ADDRESS_ISSUE" -> "helloAddress";
            case "COD_NOT_READY" -> "helloCod";
            case "CUSTOMER_REFUSED" -> "helloRefused";
            case "FUTURE_DELIVERY_REQUESTED" -> "helloFuture";
            default -> "helloUnreachable";
        };
    }

    // Order of texts: English, Hinglish, Hindi, Tamil.
    private static final Map<String, String[]> TEXT = Map.ofEntries(
            Map.entry("reminder", new String[]{
                    "Reminder: please reply so we can deliver your order.",
                    "Reminder: order deliver karne ke liye reply kijiye.",
                    "रिमाइंडर: ऑर्डर डिलीवर करने के लिए कृपया जवाब दें।",
                    "நினைவூட்டல்: உங்கள் ஆர்டரை டெலிவரி செய்ய பதில் அனுப்புங்கள்."}),
            Map.entry("helloAddress", new String[]{
                    "We could not deliver your order due to an address problem. Please send the full address with landmark and pincode.",
                    "Address problem ki wajah se delivery nahi ho payi. Poora address, landmark aur pincode bhejiye.",
                    "पते की समस्या के कारण डिलीवरी नहीं हो सकी। पूरा पता, लैंडमार्क और पिनकोड भेजें।",
                    "முகவரிப் பிரச்சனையால் டெலிவரி ஆகவில்லை. முழு முகவரி, அடையாள இடம், பின்கோடு அனுப்புங்கள்."}),
            Map.entry("helloCod", new String[]{
                    "We could not deliver your cash on delivery order. You can pay online or choose another day and slot.",
                    "Aapka COD order deliver nahi ho paya. Online pay karein ya naya din aur time batayein.",
                    "आपका COD ऑर्डर डिलीवर नहीं हो सका। ऑनलाइन भुगतान करें या नया दिन और समय बताएं।",
                    "உங்கள் COD ஆர்டர் டெலிவரி ஆகவில்லை. ஆன்லைனில் பணம் செலுத்தலாம் அல்லது வேறு நாள், நேரம் சொல்லுங்கள்."}),
            Map.entry("helloRefused", new String[]{
                    "Your order was marked as refused. Would you like another delivery, or did you not place this order?",
                    "Aapka order refused mark hua hai. Dobara delivery chahiye, ya aapne order nahi kiya?",
                    "आपका ऑर्डर अस्वीकार दर्ज हुआ है। क्या दोबारा डिलीवरी चाहिए, या आपने ऑर्डर नहीं किया?",
                    "உங்கள் ஆர்டர் மறுக்கப்பட்டதாகப் பதிவாகியுள்ளது. மீண்டும் டெலிவரி வேண்டுமா, அல்லது நீங்கள் ஆர்டர் செய்யவில்லையா?"}),
            Map.entry("helloFuture", new String[]{
                    "You asked for delivery on a later date. Which day and slot: morning, afternoon or evening?",
                    "Aapne baad mein delivery maangi thi. Kaunsa din aur time: subah, dopahar ya shaam?",
                    "आपने बाद में डिलीवरी माँगी थी। कौन सा दिन और समय: सुबह, दोपहर या शाम?",
                    "பிறகு டெலிவரி கேட்டிருந்தீர்கள். எந்த நாள், நேரம்: காலை, மதியம் அல்லது மாலை?"}),
            Map.entry("helloUnreachable", new String[]{
                    "We tried to deliver your order but could not reach you. Which day and slot suits you?",
                    "Delivery ke time aapse contact nahi ho paya. Kaunsa din aur time theek rahega?",
                    "डिलीवरी के समय आपसे संपर्क नहीं हो सका। कौन सा दिन और समय ठीक रहेगा?",
                    "டெலிவரியின்போது உங்களைத் தொடர்பு கொள்ள முடியவில்லை. எந்த நாள், நேரம் வசதி?"}),
            Map.entry("optedOut", new String[]{
                    "You have opted out. You will not receive further messages.",
                    "Aap opt out ho gaye hain. Ab koi message nahi aayega.",
                    "आप ऑप्ट आउट हो गए हैं। अब कोई संदेश नहीं आएगा।",
                    "நீங்கள் விலகிவிட்டீர்கள். இனி செய்திகள் வராது."}),
            Map.entry("abusive", new String[]{
                    "We are sorry for the trouble. We will end this chat now.",
                    "Pareshani ke liye maafi. Hum yeh chat ab band kar rahe hain.",
                    "परेशानी के लिए क्षमा करें। हम यह चैट अब बंद कर रहे हैं।",
                    "சிரமத்திற்கு வருந்துகிறோம். இந்த உரையாடலை முடிக்கிறோம்."}),
            Map.entry("closed", new String[]{
                    "This chat is now handled by our team or is closed.",
                    "Yeh chat ab hamari team dekh rahi hai ya band hai.",
                    "यह चैट अब हमारी टीम देख रही है या बंद है।",
                    "இந்த உரையாடலை எங்கள் குழு கவனிக்கிறது அல்லது அது முடிந்துவிட்டது."}),
            Map.entry("already", new String[]{
                    "Your request is already recorded.",
                    "Aapki request pehle hi record ho chuki hai.",
                    "आपका अनुरोध पहले ही दर्ज हो चुका है।",
                    "உங்கள் கோரிக்கை ஏற்கனவே பதிவாகியுள்ளது."}),
            Map.entry("done", new String[]{
                    "Done. Your request has been recorded.",
                    "Ho gaya. Aapki request record ho gayi hai.",
                    "हो गया। आपका अनुरोध दर्ज हो गया है।",
                    "முடிந்தது. உங்கள் கோரிக்கை பதிவாகிவிட்டது."}),
            Map.entry("failed", new String[]{
                    "We could not complete that just now. Please reply yes again shortly.",
                    "Abhi yeh complete nahi ho paya. Thodi der mein phir yes bhejiye.",
                    "अभी यह पूरा नहीं हो सका। थोड़ी देर में फिर हाँ भेजें।",
                    "இப்போது முடிக்க முடியவில்லை. சிறிது நேரத்தில் மீண்டும் ஆம் என்று அனுப்புங்கள்."}),
            Map.entry("menu", new String[]{
                    "I can reschedule delivery, update the address, switch to online payment or arrange a return. What would you like?",
                    "Main delivery reschedule, address update, online payment ya return kar sakta hoon. Aap kya chahenge?",
                    "मैं डिलीवरी का समय बदलने, पता अपडेट करने, ऑनलाइन भुगतान या रिटर्न में मदद कर सकता हूँ। आप क्या चाहेंगे?",
                    "டெலிவரி நேரம் மாற்றுதல், முகவரி திருத்தம், ஆன்லைன் கட்டணம் அல்லது ரிட்டர்ன் செய்யலாம். எது வேண்டும்?"}),
            Map.entry("confirmRto", new String[]{
                    "Should we return this order? Reply yes to confirm.",
                    "Kya yeh order return kar dein? Confirm karne ke liye yes bhejiye.",
                    "क्या यह ऑर्डर वापस कर दें? पुष्टि के लिए हाँ भेजें।",
                    "இந்த ஆர்டரைத் திருப்பி அனுப்பலாமா? உறுதிசெய்ய ஆம் என்று அனுப்புங்கள்."}),
            Map.entry("confirmPrepaid", new String[]{
                    "Switch this order to online payment? Reply yes to confirm.",
                    "Is order ko online payment mein badal dein? Yes bhejiye.",
                    "इस ऑर्डर को ऑनलाइन भुगतान में बदल दें? हाँ भेजें।",
                    "இந்த ஆர்டரை ஆன்லைன் கட்டணத்திற்கு மாற்றலாமா? ஆம் என்று அனுப்புங்கள்."}),
            Map.entry("notCod", new String[]{
                    "Online payment conversion is not available for this order.",
                    "Is order ke liye online payment conversion available nahi hai.",
                    "इस ऑर्डर के लिए ऑनलाइन भुगतान में बदलाव उपलब्ध नहीं है।",
                    "இந்த ஆர்டருக்கு ஆன்லைன் கட்டண மாற்றம் இல்லை."}),
            Map.entry("confirmSlot", new String[]{
                    "Deliver on",
                    "Delivery is din karein:",
                    "डिलीवरी इस दिन करें:",
                    "டெலிவரி தேதி:"}),
            Map.entry("yesToConfirm", new String[]{
                    "Reply yes to confirm.",
                    "Confirm karne ke liye yes bhejiye.",
                    "पुष्टि के लिए हाँ भेजें।",
                    "உறுதிசெய்ய ஆம் என்று அனுப்புங்கள்."}),
            Map.entry("MORNING", new String[]{
                    "morning",
                    "subah",
                    "सुबह",
                    "காலை"}),
            Map.entry("AFTERNOON", new String[]{
                    "afternoon",
                    "dopahar",
                    "दोपहर",
                    "மதியம்"}),
            Map.entry("EVENING", new String[]{
                    "evening",
                    "shaam",
                    "शाम",
                    "மாலை"}),
            Map.entry("badDate", new String[]{
                    "Please choose today or one of the next 3 days, not Sunday.",
                    "Aaj se agle 3 din mein se chuniye, Sunday nahi.",
                    "आज से अगले 3 दिनों में से चुनें, रविवार नहीं।",
                    "இன்று முதல் 3 நாட்களுக்குள் தேர்வு செய்யுங்கள், ஞாயிறு இல்லை."}),
            Map.entry("askSlot", new String[]{
                    "Please tell me both the day and the slot: morning, afternoon or evening.",
                    "Din aur time dono batayein: subah, dopahar ya shaam.",
                    "दिन और समय दोनों बताएं: सुबह, दोपहर या शाम।",
                    "நாள், நேரம் இரண்டும் சொல்லுங்கள்: காலை, மதியம் அல்லது மாலை."}),
            Map.entry("askAddress", new String[]{
                    "Please send house and street, a landmark (near ...) and the pincode.",
                    "Ghar aur street, landmark (... ke paas) aur pincode bhejiye.",
                    "घर और गली, लैंडमार्क और पिनकोड भेजें।",
                    "வீடு, தெரு, அடையாள இடம் (near ...), பின்கோடு அனுப்புங்கள்."}),
            Map.entry("notServiceable", new String[]{
                    "We do not deliver to that pincode. Please send another address.",
                    "Us pincode par delivery nahi hoti. Doosra address bhejiye.",
                    "उस पिनकोड पर डिलीवरी नहीं होती। दूसरा पता भेजें।",
                    "அந்தப் பின்கோடுக்கு டெலிவரி இல்லை. வேறு முகவரி அனுப்புங்கள்."}),
            Map.entry("confirmAddress", new String[]{
                    "New address:",
                    "Naya address:",
                    "नया पता:",
                    "புதிய முகவரி:"})
    );

    private String say(String lang, String key) {
        int i = switch (lang) {
            case "hinglish" -> 1;
            case "hi" -> 2;
            case "ta" -> 3;
            default -> 0;
        };
        return TEXT.get(key)[i];
    }

    private MessageResponse reply(String text) {
        return new MessageResponse(List.of(new MessageText(text)));
    }

    public record StartResponse(
            Long conversation_id,
            List<MessageText> messages) {}

    public record MessageResponse(
            List<MessageText> messages) {}

    public record MessageText(String text) {}
}
