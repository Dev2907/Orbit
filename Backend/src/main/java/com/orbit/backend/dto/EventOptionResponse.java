package com.orbit.backend.dto;

import java.time.Instant;
import java.util.UUID;

public record EventOptionResponse(
		UUID id,
		String name,
		Instant startsAt,
		Instant endsAt
) {
}
