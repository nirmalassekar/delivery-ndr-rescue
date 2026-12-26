package com.nirmala.deliveryndrrescue;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.nirmala.deliveryndrrescue.service.NdrConversationService;

@RestController
@RequestMapping("/api/conversations")
public class NdrConversationController {

    private final NdrConversationService conversationService;

    public NdrConversationController(NdrConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping("/{ndrId}/start")
    public NdrConversation startConversation(
            @PathVariable String ndrId,
            @RequestParam(defaultValue = "en") String language) {
        return conversationService.createConversation(ndrId, language);
    }

    @PostMapping("/{ndrId}/reply")
    public String customerReply(
            @PathVariable String ndrId,
            @RequestBody MessageRequest request) {

        if (request.message() == null || request.message().isBlank()) {
            return "Message cannot be empty.";
        }

        if (request.message().length() > 2000) {
            return "Message is too long.";
        }

        String result = conversationService.saveCustomerMessage(
        ndrId, request.message());

if ("ABUSIVE_CLOSED".equals(result)) {
    return "We understand you are upset. We will end this conversation now. Our support team can assist you if needed.";
}

return result;
    }

    @GetMapping("/{ndrId}/messages")
    public List<NdrChatMessage> getMessages(@PathVariable String ndrId) {
        return conversationService.getMessages(ndrId);
    }

    @PostMapping("/{ndrId}/opt-out")
    public String optOut(@PathVariable String ndrId) {
        conversationService.optOut(ndrId);
        return "Customer opted out successfully.";
    }

    @PostMapping("/{ndrId}/reminder")
    public String sendReminder(@PathVariable String ndrId) {
        conversationService.markReminderSent(ndrId);
        return "Reminder status updated.";
    }

    @PostMapping("/{ndrId}/escalate")
    public String escalate(@PathVariable String ndrId) {
        conversationService.escalateConversation(ndrId);
        return "Escalation status updated.";
    }

    public record MessageRequest(String message) {}
}