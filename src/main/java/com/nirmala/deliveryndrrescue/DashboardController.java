
package com.nirmala.deliveryndrrescue;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nirmala.deliveryndrrescue.repository.NdrEventRepository;
import com.nirmala.deliveryndrrescue.repository.NdrConversationRepository;
import com.nirmala.deliveryndrrescue.repository.NdrChatMessageRepository;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final NdrEventRepository eventRepository;
    private final NdrConversationRepository conversationRepository;
    private final NdrChatMessageRepository messageRepository;

    public DashboardController(
            NdrEventRepository eventRepository,
            NdrConversationRepository conversationRepository,
            NdrChatMessageRepository messageRepository) {
        this.eventRepository = eventRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    @GetMapping
    public Map<String, Object> getDashboard() {

        Map<String, Object> metrics = Map.of(
                "totalNdrEvents", eventRepository.count(),
                "totalConversations", conversationRepository.count(),
                "activeConversations", conversationRepository.countByStatus("ACTIVE"),
                "escalatedConversations", conversationRepository.countByStatus("ESCALATED"),
                "optedOutConversations", conversationRepository.countByOptedOutTrue()
        );

        return Map.of(
                "metrics", metrics,
                "ndrEvents", eventRepository.findAll(),
                "conversations", conversationRepository.findAll()
        );
    }

    @GetMapping("/history/{ndrId}")
    public ResponseEntity<?> getConversationHistory(
            @PathVariable String ndrId) {

        if (!conversationRepository.existsByNdrId(ndrId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Conversation not found"));
        }

        return ResponseEntity.ok(
                messageRepository.findByNdrIdOrderByCreatedAtAsc(ndrId)
        );
    }

    @PatchMapping("/{ndrId}/takeover")
    public ResponseEntity<?> takeOverConversation(
            @PathVariable String ndrId) {

        return conversationRepository.findByNdrId(ndrId)
                .map(conversation -> {
                    conversation.setStatus("HUMAN_TAKEOVER");
                    conversation.setEscalationRequired(true);
                    conversationRepository.save(conversation);

                    return ResponseEntity.ok(
                            Map.of(
                                    "message", "Human takeover assigned successfully",
                                    "ndrId", ndrId,
                                    "status", conversation.getStatus()
                            )
                    );
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("message", "Conversation not found")));
    }
}
