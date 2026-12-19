package com.orbit.backend.dto;

public record AuthenticationSession(AuthTokenResponse response, String refreshToken) {
}
