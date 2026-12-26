
package com.nirmala.deliveryndrrescue.service;

import java.time.LocalDate;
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

    private final Map<Long, String> conversationApiKeys =
            new ConcurrentHashMap<>();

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

        NdrEvent event = ndrEventRepository.findByAwb(awb)
                .orElseGet(NdrEvent::new);

        event.setAwb(awb);
        event.setNdrId(root.path("ndr_id").asText(
                root.path("id").asText(awb)));
        event.setReasonCode(root.path("reason_code").asText(""));
        event.setCourierRemark(root.path("courier_remark").asText(""));
        event.setAttemptNo(root.path("attempt_no").asInt(1));
        event.setPaymentMode(root.path("payment_mode").asText(""));

        ndrEventRepository.save(event);

        var conversation = conversationService.createConversation(
                event.getNdrId(), "en");

        conversationApiKeys.put(conversation.getId(), apiKey);

        String greeting = "Hello! We noticed a delivery issue with your shipment. "
                + "Please tell us how we can help you receive your order.";

        return new StartResponse(
                conversation.getId(),
                List.of(new MessageText(greeting)));
    }

    public MessageResponse message(Long id, String text) throws Exception {

        var conversation = conversationRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        String apiKey = conversationApiKeys.get(id);

        if (apiKey == null) {
            throw new IllegalArgumentException(
                    "TMS API key not found. Please start a new conversation.");
        }

        String ndrId = conversation.getNdrId();

        NdrEvent event = ndrEventRepository.findByNdrId(ndrId)
                .orElseThrow(() ->
                        new IllegalArgumentException("NDR event not found"));

        String awb = event.getAwb();
        String message = text.trim();
        String lower = message.toLowerCase(Locale.ROOT);

        if (conversation.isOptedOut()) {
            return reply("You have opted out. No further messages will be sent.");
        }

        if (message.equalsIgnoreCase("STOP")) {
            String result = conversationService.saveCustomerMessage(
                    ndrId, message, null);

            if ("OPTED_OUT".equals(result)) {
                workflowService.optOutShipment(
                        awb, UUID.randomUUID().toString(), apiKey);
            }

            return reply("You have been opted out successfully. "
                    + "You will not receive further messages.");
        }

        if (isAbusive(lower)) {
            conversationService.saveCustomerMessage(
                    ndrId, message, null);

            return reply("We understand your concern. "
                    + "We will end this conversation now. "
                    + "Our support team can assist you if needed.");
        }

        String response;

        if (containsAny(lower, "not ordered", "did not order",
                "didn't order", "never ordered", "not my order")) {

            response = "Please confirm that you did not place this order. "
                    + "We will request RTO only after your confirmation.";

        } else if (containsAny(lower, "confirm rto", "yes rto",
                "return to origin", "send it back")) {

            workflowService.requestShipmentRto(
                    awb, "Customer confirmed order return",
                    true, UUID.randomUUID().toString(), apiKey);

            response = "Your return-to-origin request has been submitted.";

        } else if (containsAny(lower, "prepaid", "pay online",
                "convert to prepaid", "cod not ready")) {

            if (!"COD".equalsIgnoreCase(event.getPaymentMode())) {
                response = "This shipment is not a COD order.";
            } else if (event.getCodAmount() == null
                    || event.getCodAmount() <= 0) {
                response = "We could not verify the COD amount. "
                        + "Our support team will assist you.";
            } else {
                workflowService.convertShipmentToPrepaid(
                        awb, event.getPaymentMode(), event.getCodAmount(),
                        UUID.randomUUID().toString(), apiKey);

                response = "Your prepaid conversion request has been submitted.";
            }

        } else if (containsAny(lower, "reschedule", "deliver tomorrow",
                "deliver today", "another day")) {

            Matcher dateMatcher = Pattern.compile(
                    "\\b(\\d{4}-\\d{2}-\\d{2})\\b").matcher(message);

            String slot = findSlot(lower);

            if (!dateMatcher.find() || slot == null) {
                response = "Please provide a delivery date in YYYY-MM-DD "
                        + "format and a slot: morning, afternoon or evening.";
            } else {
                LocalDate date = LocalDate.parse(dateMatcher.group(1));

                workflowService.rescheduleShipment(
                        awb, date, slot, "Customer requested reschedule",
                        UUID.randomUUID().toString(), apiKey);

                response = "Your delivery reattempt has been requested.";
            }

        } else if (lower.startsWith("address:")) {

            String[] parts = message.substring(8).split("\\|");

            if (parts.length != 4) {
                response = "Please send address details in this format: "
                        + "ADDRESS: house number and street | landmark | city | pincode";
            } else {
                String line1 = parts[0].trim();
                String landmark = parts[1].trim();
                String city = parts[2].trim();
                String pincode = parts[3].trim();

                workflowService.validateAddress(
                        line1, landmark, pincode);

                var serviceability =
                        workflowService.checkPincodeServiceability(pincode);

                if (serviceability.path("serviceable").asBoolean(false)) {
                    workflowService.updateShipmentAddress(
                            awb, line1, landmark, city, pincode,
                            UUID.randomUUID().toString(), apiKey);

                    response = "Your address update request has been submitted.";
                } else {
                    response = "Sorry, this pincode is not serviceable. "
                            + "Please provide another delivery address.";
                }
            }

        } else {
            response = "We can help you reschedule delivery, update your address, "
                    + "convert COD to prepaid, or request a return. "
                    + "Please tell us what you would like to do.";
        }

        String result = conversationService.saveCustomerMessage(
                ndrId, message, response);

        if ("ABUSIVE_CLOSED".equals(result)) {
            return reply("We understand your concern. "
                    + "We will end this conversation now. "
                    + "Our support team can assist you if needed.");
        }

        if (!"Customer message saved successfully.".equals(result)) {
            return reply("This conversation cannot accept further messages.");
        }

        return reply(response);
    }

    private boolean isAbusive(String text) {
        String[] words = {
            "fuck", "shit", "bitch", "bastard",
            "idiot", "stupid", "moron"
        };

        for (String word : words) {
            if (Pattern.compile("\\b" + word + "\\b").matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private String findSlot(String text) {
        if (text.contains("morning")) return "MORNING";
        if (text.contains("afternoon")) return "AFTERNOON";
        if (text.contains("evening")) return "EVENING";
        return null;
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
