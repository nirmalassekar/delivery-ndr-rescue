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

        if (conversation.isOptedOut()) {
            return false;
        }

        conversation.setStatus("CUSTOMER_REPLIED");
        return true;
    }

    @Transactional
    public boolean saveCustomerMessage(String ndrId, String message) {

        NdrConversation conversation = repository.findByNdrId(ndrId)
                .orElseThrow(() -> new RuntimeException("Conversation not found"));

        if (conversation.isOptedOut()) {
            return false;
        }

        NdrChatMessage chatMessage = new NdrChatMessage();
        chatMessage.setNdrId(ndrId);
        chatMessage.setMessage(message);
        chatMessage.setSender("CUSTOMER");

        messageRepository.save(chatMessage);

        if ("STOP".equalsIgnoreCase(message.trim())) {
    conversation.setOptedOut(true);
    conversation.setStatus("OPTED_OUT");
} else {
    conversation.setStatus("CUSTOMER_REPLIED");

    NdrChatMessage botMessage = new NdrChatMessage();
    botMessage.setNdrId(ndrId);
    botMessage.setSender("BOT");
    botMessage.setMessage(
        "Thank you for confirming. We will coordinate your delivery."
    );
    messageRepository.save(botMessage);
}
        return true;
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