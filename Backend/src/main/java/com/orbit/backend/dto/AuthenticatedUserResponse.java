package com.orbit.backend.dto;

import java.util.UUID;
public record AuthenticatedUserResponse(UUID id, String email, String username) {
}
