package com.orbit.backend.dto;

import java.time.Instant;
import java.util.UUID;

public record SignupResponse(UUID id, String email, String username, Instant createdAt) {
}
