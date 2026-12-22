package com.orbit.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskResponse(
		UUID id,
		UUID calendarId,
		UUID eventId,
		String eventName,
		String name,
		String description,
		Instant deadline,
		Integer remindBeforeMinutes,
		Integer priority,
		String status,
		List<String> tags,
		List<TaskLinkResponse> links,
		Instant createdAt,
		Instant updatedAt
) {
	public record TaskLinkResponse(UUID id, String label, String url) {
	}
}
