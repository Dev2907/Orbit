package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "calendar_memberships")
@IdClass(CalendarMembershipId.class)
public class CalendarMembership {

	@Id
	@Column(name = "calendar_id", nullable = false, updatable = false)
	private UUID calendarId;

	@Id
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "role", nullable = false, columnDefinition = "text")
	private String role;

	@Column(name = "joined_at", nullable = false, updatable = false)
	private Instant joinedAt;

	protected CalendarMembership() {
	}

	public CalendarMembership(UUID calendarId, UUID userId, String role) {
		this.calendarId = calendarId;
		this.userId = userId;
		this.role = role;
	}

	@PrePersist
	void setJoinedAt() {
		if (joinedAt == null) {
			joinedAt = Instant.now();
		}
	}
}
