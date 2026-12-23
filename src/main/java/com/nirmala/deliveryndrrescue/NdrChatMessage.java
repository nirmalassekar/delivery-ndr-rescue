package com.nirmala.deliveryndrrescue;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "ndr_chat_messages")
public class NdrChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String ndrId;

    @Column(nullable = false, length = 2000)
    private String message;

    @Column(nullable = false)
    private String sender;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public String getNdrId() {
        return ndrId;
    }

    public void setNdrId(String ndrId) {
        this.ndrId = ndrId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}