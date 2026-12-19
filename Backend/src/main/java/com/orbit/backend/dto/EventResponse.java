package com.orbit.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventResponse(
		UUID id,
		UUID calendarId,
		String name,
		String details,
		Instant startsAt,
		Instant endsAt,
		Integer remindBeforeMinutes,
		List<String> tags,
		List<EventLinkResponse> links,
		List<PreparationTaskResponse> prepTasks,
		Instant createdAt,
		Instant updatedAt
) {
	public record EventLinkResponse(UUID id, String label, String url) {
	}

	public record PreparationTaskResponse(UUID id, String name, boolean completed) {
	}
}
