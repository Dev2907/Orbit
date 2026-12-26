package com.orbit.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "task_id")
    private UUID taskId;
    @Column(name = "event_id")
    private UUID eventId;
    @Column(nullable = false, columnDefinition = "text")
    private String message;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Notification() {}

    public UUID getId() { return id; }
    public UUID getTaskId() { return taskId; }
    public UUID getEventId() { return eventId; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
