
package com.nirmala.deliveryndrrescue.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nirmala.deliveryndrrescue.NdrConversation;

@Repository
public interface NdrConversationRepository
        extends JpaRepository<NdrConversation, Long> {

    Optional<NdrConversation> findByNdrId(String ndrId);

    boolean existsByNdrId(String ndrId);

    long countByStatus(String status);

    long countByOptedOutTrue();

    List<NdrConversation>
    findByStatusAndOptedOutFalseAndReminderSentFalseAndCreatedAtBefore(
            String status, LocalDateTime createdAt);

    List<NdrConversation>
    findByStatusAndOptedOutFalseAndReminderSentTrueAndReminderSentAtBefore(
            String status, LocalDateTime reminderSentAt);
}
