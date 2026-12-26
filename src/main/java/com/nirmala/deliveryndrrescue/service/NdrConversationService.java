
package com.nirmala.deliveryndrrescue.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nirmala.deliveryndrrescue.NdrChatMessage;
import com.nirmala.deliveryndrrescue.NdrConversation;
import com.nirmala.deliveryndrrescue.repository.NdrChatMessageRepository;
import com.nirmala.deliveryndrrescue.repository.NdrConversationRepository;

@Service
public class NdrConversationService {

    private final NdrConversationRepository repository;
    private final NdrChatMessageRepository messageRepository;

    public NdrConversationService(
            NdrConversationRepository repository,
            NdrChatMessageRepository messageRepository) {
        this.repository = repository;
        this.messageRepository = messageRepository;
    }

    public NdrConversation createConversation(String ndrId, String language) {
        return repository.findByNdrId(ndrId)
                .orElseGet(() -> {
                    NdrConversation conversation = new NdrConversation();
                    conversation.setNdrId(ndrId);
                    conversation.setLanguage(language);
                    return repository.save(conversation);
                });
    }

    @Transactional
    public void optOut(String ndrId) {
        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        conversation.setOptedOut(true);
        conversation.setStatus("OPTED_OUT");
    }

    @Transactional
    public void markReminderSent(String ndrId) {
        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        if (!conversation.isOptedOut()
                && !conversation.isReminderSent()
                && "ACTIVE".equals(conversation.getStatus())) {
            conversation.setReminderSent(true);
            conversation.setReminderSentAt(LocalDateTime.now());
        }
    }

    @Transactional
    public boolean markCustomerReplied(String ndrId) {
        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        if (conversation.isOptedOut()
                || !"ACTIVE".equals(conversation.getStatus())) {
            return false;
        }

        conversation.setStatus("CUSTOMER_REPLIED");
        return true;
    }

    @Transactional
    public String saveCustomerMessage(String ndrId, String message) {
        return saveCustomerMessage(
                ndrId,
                message,
                "Thank you for your response. We will coordinate your delivery."
        );
    }

    @Transactional
    public String saveCustomerMessage(
            String ndrId, String message, String botReply) {

        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        if (conversation.isOptedOut()) {
            return "Reply blocked: Customer has opted out.";
        }

        if ("STOP".equalsIgnoreCase(message.trim())) {
            NdrChatMessage chatMessage = new NdrChatMessage();
            chatMessage.setNdrId(ndrId);
            chatMessage.setMessage(message);
            chatMessage.setSender("CUSTOMER");
            messageRepository.save(chatMessage);

            conversation.setOptedOut(true);
            conversation.setStatus("OPTED_OUT");
            return "OPTED_OUT";
        }

        if (!"ACTIVE".equals(conversation.getStatus())
                && !"CUSTOMER_REPLIED".equals(conversation.getStatus())) {
            return "Reply blocked: Conversation is not active.";
        }

        NdrChatMessage chatMessage = new NdrChatMessage();
        chatMessage.setNdrId(ndrId);
        chatMessage.setMessage(message);
        chatMessage.setSender("CUSTOMER");
        messageRepository.save(chatMessage);

        if (isAbusiveMessage(message)) {
            conversation.setStatus("CLOSED_ABUSIVE");

            NdrChatMessage botMessage = new NdrChatMessage();
            botMessage.setNdrId(ndrId);
            botMessage.setSender("BOT");
            botMessage.setMessage(
                    "We understand you are upset. We will end this conversation now. "
                    + "Our support team can assist you if needed."
            );
            messageRepository.save(botMessage);

            return "ABUSIVE_CLOSED";
        }

        conversation.setStatus("CUSTOMER_REPLIED");

        if (botReply != null && !botReply.isBlank()) {
            NdrChatMessage botMessage = new NdrChatMessage();
            botMessage.setNdrId(ndrId);
            botMessage.setSender("BOT");
            botMessage.setMessage(botReply);
            messageRepository.save(botMessage);
        }

        return "Customer message saved successfully.";
    }

    private boolean isAbusiveMessage(String message) {
        String text = message.toLowerCase();

        String[] abusiveWords = {
            "fuck", "shit", "bitch", "bastard",
            "idiot", "stupid", "moron"
        };

        for (String word : abusiveWords) {
            if (text.matches(".*\\b" + word + "\\b.*")) {
                return true;
            }
        }

        return false;
    }

    public List<NdrChatMessage> getMessages(String ndrId) {
        return messageRepository.findByNdrIdOrderByCreatedAtAsc(ndrId);
    }

    @Transactional
    public void escalateConversation(String ndrId) {
        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        if (!conversation.isOptedOut()
                && conversation.isReminderSent()
                && "ACTIVE".equals(conversation.getStatus())) {
            conversation.setEscalationRequired(true);
            conversation.setStatus("ESCALATED");
            conversation.setEscalationAt(LocalDateTime.now());
        }
    }
}
