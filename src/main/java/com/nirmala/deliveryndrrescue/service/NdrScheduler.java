
package com.nirmala.deliveryndrrescue.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.nirmala.deliveryndrrescue.NdrConversation;
import com.nirmala.deliveryndrrescue.repository.NdrConversationRepository;

@Component
public class NdrScheduler {

    private final NdrConversationRepository repository;
    private final NdrConversationService service;

    private final EvaluationService evaluationService;

    public NdrScheduler(
            EvaluationService evaluationService,
            NdrConversationRepository repository,
            NdrConversationService service) {
        this.repository = repository;
        this.evaluationService = evaluationService;
        this.service = service;
    }

    @Scheduled(fixedDelay = 60000)
    public void checkReminderAndEscalation() {

        LocalDateTime now = LocalDateTime.now();

        List<NdrConversation> reminderDue =
                repository.findByStatusAndOptedOutFalseAndReminderSentFalseAndCreatedAtBefore(
                        "ACTIVE", now.minusMinutes(15));

        for (NdrConversation conversation : reminderDue) {

            service.markReminderSent(conversation.getNdrId());

            service.saveBotMessage(conversation.getNdrId(),
                    evaluationService.reminderText(conversation.getLanguage()));
            service.addTimeline(conversation.getNdrId(),
                    "REMINDER_SENT", "No reply for 15 minutes");

            System.out.println(
                    "REMINDER saved for NDR: "
                    + conversation.getNdrId());
        }

        List<NdrConversation> escalationDue =
                repository.findByStatusAndOptedOutFalseAndReminderSentTrueAndReminderSentAtBefore(
                        "ACTIVE", now.minusMinutes(15));

        for (NdrConversation conversation : escalationDue) {

            service.escalateConversation(conversation.getNdrId());
            service.addTimeline(conversation.getNdrId(),
                    "ESCALATED", "Handed to ops: no reply");

            System.out.println(
                    "OPERATIONS ESCALATION triggered for NDR: "
                    + conversation.getNdrId());
        }
    }
}
