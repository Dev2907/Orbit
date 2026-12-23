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
@Table(name = "events")
public class Event {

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

	@Column(name = "name", nullable = false, columnDefinition = "text")
	private String name;

	@Column(name = "details", columnDefinition = "text")
	private String details;

	@Column(name = "starts_at", nullable = false)
	private Instant startsAt;

	@Column(name = "ends_at", nullable = false)
	private Instant endsAt;

	@Column(name = "remind_before_minutes")
	private Integer remindBeforeMinutes;

	@Column(name = "archived_at")
	private Instant archivedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Event() {
	}

	public Event(
			OrbitCalendar calendar,
			User createdBy,
			String name,
			String details,
			Instant startsAt,
			Instant endsAt,
			Integer remindBeforeMinutes) {
		this.calendar = calendar;
		this.createdBy = createdBy;
		this.name = name;
		this.details = details;
		this.startsAt = startsAt;
		this.endsAt = endsAt;
		this.remindBeforeMinutes = remindBeforeMinutes;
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

	public String getName() {
		return name;
	}

	public String getDetails() {
		return details;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public Instant getEndsAt() {
		return endsAt;
	}

	public Integer getRemindBeforeMinutes() {
		return remindBeforeMinutes;
	}

	public Instant getArchivedAt() {
		return archivedAt;
	}

	public void archive(Instant archivedAt) {
		this.archivedAt = archivedAt;
	}

	public void restore() {
		this.archivedAt = null;
	}

	public void update(String name, String details, Instant startsAt, Instant endsAt, Integer remindBeforeMinutes) {
		this.name = name;
		this.details = details;
		this.startsAt = startsAt;
		this.endsAt = endsAt;
		this.remindBeforeMinutes = remindBeforeMinutes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
