package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "event_tags")
@IdClass(EventTagId.class)
public class EventTag {

	@Id
	@Column(name = "event_id", nullable = false, updatable = false)
	private UUID eventId;

	@Id
	@Column(name = "tag_id", nullable = false, updatable = false)
	private UUID tagId;

	@Column(name = "calendar_id", nullable = false, updatable = false)
	private UUID calendarId;

	protected EventTag() {
	}

	public EventTag(UUID eventId, UUID tagId, UUID calendarId) {
		this.eventId = eventId;
		this.tagId = tagId;
		this.calendarId = calendarId;
	}
}
