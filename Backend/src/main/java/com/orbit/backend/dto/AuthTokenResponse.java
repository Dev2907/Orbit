package com.orbit.backend.dto;

public record AuthTokenResponse(
		String accessToken,
		String tokenType,
		long expiresInSeconds,
		AuthenticatedUserResponse user
) {
}
