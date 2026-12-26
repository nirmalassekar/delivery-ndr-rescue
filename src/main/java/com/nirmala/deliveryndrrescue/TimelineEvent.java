package com.nirmala.deliveryndrrescue;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "ndr_timeline")
public class TimelineEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ndrId;
    private String type;

    @Column(length = 500)
    private String detail;

    private LocalDateTime createdAt = LocalDateTime.now();

    public TimelineEvent() {
    }

    public TimelineEvent(String ndrId, String type, String detail) {
        this.ndrId = ndrId;
        this.type = type;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public String getNdrId() { return ndrId; }
    public String getType() { return type; }
    public String getDetail() { return detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
