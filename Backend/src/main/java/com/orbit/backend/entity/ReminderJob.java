package com.orbit.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "reminder_jobs")
public class ReminderJob {
    public enum Status { PENDING, CLAIMED, COMPLETED, FAILED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "lease_expires_at")
    private Instant leaseExpiresAt;

    @Column(name = "lease_token")
    private UUID leaseToken;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ReminderJob() {
    }

    public ReminderJob(UUID userId, UUID taskId, UUID eventId, Instant scheduledAt) {
        this.userId = userId;
        this.taskId = taskId;
        this.eventId = eventId;
        this.scheduledAt = scheduledAt;
        this.status = Status.PENDING;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getTaskId() { return taskId; }
    public UUID getEventId() { return eventId; }
    public Status getStatus() { return status; }
    public Instant getLeaseExpiresAt() { return leaseExpiresAt; }

    public void complete() {
        status = Status.COMPLETED;
        leaseExpiresAt = null;
        leaseToken = null;
    }

    public void cancel() {
        status = Status.CANCELLED;
        leaseExpiresAt = null;
        leaseToken = null;
    }
}
