package com.orbit.backend.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class EventTagId implements Serializable {
	private UUID eventId;
	private UUID tagId;

	public EventTagId() {
	}

	public EventTagId(UUID eventId, UUID tagId) {
		this.eventId = eventId;
		this.tagId = tagId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) return true;
		if (!(other instanceof EventTagId that)) return false;
		return Objects.equals(eventId, that.eventId) && Objects.equals(tagId, that.tagId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(eventId, tagId);
	}
}
