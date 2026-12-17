package com.orbit.backend.auth.dto;

import java.time.Instant;
import java.util.UUID;

public record SignupResponse(UUID id, String email, String username, Instant createdAt) {
}
