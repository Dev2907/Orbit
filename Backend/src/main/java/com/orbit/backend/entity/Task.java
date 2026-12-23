package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "calendar_id", nullable = false, updatable = false)
	private OrbitCalendar calendar;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by_user_id", nullable = false, updatable = false)
	private User createdBy;

	@Column(name = "event_id")
	private UUID eventId;

	@Column(name = "name", nullable = false, columnDefinition = "text")
	private String name;

	@Column(name = "description", columnDefinition = "text")
	private String description;

	@Column(name = "deadline_at")
	private Instant deadline;

	@Column(name = "remind_before_minutes")
	private Integer remindBeforeMinutes;

	@Column(name = "priority", nullable = false)
	private Short priority;

	@Column(name = "status", nullable = false, columnDefinition = "text")
	private String status = "OPEN";

	@Column(name = "archived_at")
	private Instant archivedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Task() {
	}

	public Task(
			OrbitCalendar calendar,
			User createdBy,
			UUID eventId,
			String name,
			String description,
			Instant deadline,
			Integer remindBeforeMinutes,
			Integer priority,
			boolean completed) {
		this.calendar = calendar;
		this.createdBy = createdBy;
		this.eventId = eventId;
		this.name = name;
		this.description = description;
		this.deadline = deadline;
		this.remindBeforeMinutes = remindBeforeMinutes;
		this.priority = priority.shortValue();
		this.status = completed ? "COMPLETED" : "OPEN";
	}

	@PrePersist
	void setTimestampsBeforeInsert() {
		Instant now = Instant.now();
		if (createdAt == null) {
			createdAt = now;
		}
		updatedAt = now;
	}

	@PreUpdate
	void setUpdatedAtBeforeUpdate() {
		updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public OrbitCalendar getCalendar() {
		return calendar;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public UUID getEventId() {
		return eventId;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public Instant getDeadline() {
		return deadline;
	}

	public Integer getRemindBeforeMinutes() {
		return remindBeforeMinutes;
	}

	public Integer getPriority() {
		return priority == null ? null : priority.intValue();
	}

	public String getStatus() {
		return status;
	}

	public void archive(Instant archivedAt) {
		this.archivedAt = archivedAt;
	}

	public Instant getArchivedAt() {
		return archivedAt;
	}

	public void restore() {
		this.archivedAt = null;
	}

	public void update(
			UUID eventId,
			String name,
			String description,
			Instant deadline,
			Integer remindBeforeMinutes,
			Integer priority,
			boolean completed) {
		this.eventId = eventId;
		this.name = name;
		this.description = description;
		this.deadline = deadline;
		this.remindBeforeMinutes = remindBeforeMinutes;
		this.priority = priority.shortValue();
		this.status = completed ? "COMPLETED" : "OPEN";
	}

	public void updatePreparation(String name, boolean completed) {
		this.name = name;
		this.status = completed ? "COMPLETED" : "OPEN";
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
