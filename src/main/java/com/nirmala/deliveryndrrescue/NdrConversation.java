package com.nirmala.deliveryndrrescue;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ndr_conversations")
public class NdrConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ndr_id", nullable = false, unique = true)
    private String ndrId;

    @Column(name = "language")
    private String language = "en";

    @Column(name = "status")
    private String status = "ACTIVE";

    @Column(name = "reminder_sent")
    private boolean reminderSent = false;

    @Column(name = "opted_out")
    private boolean optedOut = false;

    @Column(name = "escalation_required")
    private boolean escalationRequired = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "escalation_at")
    private LocalDateTime escalationAt;

    public NdrConversation() {
    }

    public Long getId() {
        return id;
    }

    public String getNdrId() {
        return ndrId;
    }

    public void setNdrId(String ndrId) {
        this.ndrId = ndrId;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isReminderSent() {
        return reminderSent;
    }

    public void setReminderSent(boolean reminderSent) {
        this.reminderSent = reminderSent;
    }

    public boolean isOptedOut() {
        return optedOut;
    }

    public void setOptedOut(boolean optedOut) {
        this.optedOut = optedOut;
    }

    public boolean isEscalationRequired() {
        return escalationRequired;
    }

    public void setEscalationRequired(boolean escalationRequired) {
        this.escalationRequired = escalationRequired;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getReminderSentAt() {
        return reminderSentAt;
    }

    public void setReminderSentAt(LocalDateTime reminderSentAt) {
        this.reminderSentAt = reminderSentAt;
    }

    public LocalDateTime getEscalationAt() {
        return escalationAt;
    }

    public void setEscalationAt(LocalDateTime escalationAt) {
        this.escalationAt = escalationAt;
    }
}