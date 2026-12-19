package com.orbit.backend.service;

import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component
public class RefreshTokenCleanupService {

	private final RefreshTokenService refreshTokenService;

	public RefreshTokenCleanupService(RefreshTokenService refreshTokenService) {
		this.refreshTokenService = refreshTokenService;
	}

	@Scheduled(cron = "0 0 * * * *", zone = "UTC")
	public void removeExpiredTokens() {
		refreshTokenService.deleteExpired(Instant.now());
	}
}
