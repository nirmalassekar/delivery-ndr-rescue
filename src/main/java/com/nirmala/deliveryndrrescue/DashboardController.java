
package com.nirmala.deliveryndrrescue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nirmala.deliveryndrrescue.repository.NdrEventRepository;
import com.nirmala.deliveryndrrescue.repository.NdrConversationRepository;
import com.nirmala.deliveryndrrescue.repository.NdrChatMessageRepository;
import com.nirmala.deliveryndrrescue.repository.TimelineEventRepository;
import com.nirmala.deliveryndrrescue.service.NdrConversationService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final NdrEventRepository eventRepository;
    private final NdrConversationRepository conversationRepository;
    private final NdrChatMessageRepository messageRepository;

    private final TimelineEventRepository timelineRepository;
    private final NdrConversationService conversationService;

    public DashboardController(
            TimelineEventRepository timelineRepository,
            NdrConversationService conversationService,
            NdrEventRepository eventRepository,
            NdrConversationRepository conversationRepository,
            NdrChatMessageRepository messageRepository) {
        this.timelineRepository = timelineRepository;
        this.conversationService = conversationService;
        this.eventRepository = eventRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    @GetMapping
    public Map<String, Object> getDashboard() {

        Map<String, Object> metrics = new HashMap<>(Map.of(
                "totalNdrEvents", eventRepository.count(),
                "totalConversations", conversationRepository.count(),
                "activeConversations", conversationRepository.countByStatus("ACTIVE"),
                "escalatedConversations", conversationRepository.countByStatus("ESCALATED"),
                "optedOutConversations", conversationRepository.countByOptedOutTrue()
        ));
        addOutcomeMetrics(metrics);

        return Map.of(
                "metrics", metrics,
                "ndrEvents", eventRepository.findAll(),
                "conversations", conversationRepository.findAll()
        );
    }

    private void addOutcomeMetrics(Map<String, Object> metrics) {
        Map<String, LocalDateTime> contacted = new HashMap<>();
        Map<String, LocalDateTime> resolved = new HashMap<>();
        Map<String, String> outcomes = new HashMap<>();

        for (var item : timelineRepository.findAll()) {
            if ("CONTACTED".equals(item.getType())) {
                contacted.merge(item.getNdrId(), item.getCreatedAt(),
                        (a, b) -> a.isBefore(b) ? a : b);
            } else if ("OUTCOME".equals(item.getType())) {
                resolved.put(item.getNdrId(), item.getCreatedAt());
                outcomes.put(item.getNdrId(), item.getDetail());
            }
        }

        long rescued = outcomes.values().stream()
                .filter(o -> !"RTO_CONFIRMED".equals(o)).count();

        double minutes = resolved.entrySet().stream()
                .filter(e -> contacted.containsKey(e.getKey()))
                .mapToLong(e -> Duration.between(
                        contacted.get(e.getKey()), e.getValue()).toSeconds())
                .average().orElse(0) / 60.0;

        String rate = System.getenv("COST_PER_CONTACT_INR");
        if (rate != null && rate.matches("\\d+(\\.\\d+)?") && rescued > 0) {
            double total = Double.parseDouble(rate) * contacted.size();
            metrics.put("costPerRescuedInr", Math.round(total * 100 / rescued) / 100.0);
        }

        metrics.put("contacted", contacted.size());
        metrics.put("resolved", resolved.size());
        metrics.put("rescuedPercent", contacted.isEmpty()
                ? 0 : Math.round(rescued * 100.0 / contacted.size()));
        metrics.put("avgMinutesToResolve", Math.round(minutes * 10) / 10.0);
    }

    @GetMapping("/timeline/{ndrId}")
    public List<Map<String, String>> timeline(@PathVariable String ndrId) {
        List<Map<String, String>> items = new ArrayList<>();

        timelineRepository.findByNdrIdOrderByCreatedAtAsc(ndrId).forEach(t ->
                items.add(Map.of("type", t.getType(),
                        "detail", String.valueOf(t.getDetail()),
                        "at", t.getCreatedAt().toString())));

        messageRepository.findByNdrIdOrderByCreatedAtAsc(ndrId).forEach(m ->
                items.add(Map.of("type", m.getSender() + "_MESSAGE",
                        "detail", m.getMessage(),
                        "at", m.getCreatedAt().toString())));

        items.sort(Comparator.comparing(i -> LocalDateTime.parse(i.get("at"))));
        return items;
    }

    @PostMapping("/{ndrId}/reply")
    public ResponseEntity<?> agentReply(@PathVariable String ndrId,
            @RequestBody Map<String, String> body) {

        String text = body.getOrDefault("message", "").trim();

        if (text.isEmpty() || text.length() > 2000
                || !conversationService.saveAgentMessage(ndrId, text)) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", "Take over the conversation first."));
        }

        return ResponseEntity.ok(Map.of("message", "Reply saved."));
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
                    conversationService.addTimeline(ndrId,
                            "HUMAN_TAKEOVER", "Ops took over");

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
