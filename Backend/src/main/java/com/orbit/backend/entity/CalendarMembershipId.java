package com.orbit.backend.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class CalendarMembershipId implements Serializable {
	private UUID calendarId;
	private UUID userId;

	public CalendarMembershipId() {
	}

	public CalendarMembershipId(UUID calendarId, UUID userId) {
		this.calendarId = calendarId;
		this.userId = userId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof CalendarMembershipId)) {
			return false;
		}
		CalendarMembershipId that = (CalendarMembershipId) other;
		return Objects.equals(calendarId, that.calendarId) && Objects.equals(userId, that.userId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(calendarId, userId);
	}
}
