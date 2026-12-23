package com.orbit.backend.service;

import com.orbit.backend.entity.RefreshToken;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.InvalidRefreshTokenException;
import com.orbit.backend.repository.RefreshTokenRepository;
import com.orbit.backend.repository.UserRepository;
import com.orbit.backend.dto.RefreshTokenGrant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class RefreshTokenService {

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final RefreshTokenRepository refreshTokenRepository;
	private final UserRepository userRepository;
	private final Duration lifetime;

	public RefreshTokenService(
			RefreshTokenRepository refreshTokenRepository,
			UserRepository userRepository,
			@Value("${orbit.security.refresh-token-ttl}") Duration lifetime) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.userRepository = userRepository;
		this.lifetime = lifetime;
	}

	/** Create and store a hashed refresh token for the user. */
	@Transactional
	public RefreshTokenGrant issue(User user) {
		return persistToken(user);
	}

	/** Consume the supplied refresh token and issue its replacement. */
	@Transactional
	public RefreshTokenGrant rotate(String rawToken) {
		if (rawToken == null || rawToken.isBlank()) {
			throw new InvalidRefreshTokenException();
		}

		Instant now = Instant.now();
		String tokenHash = hash(rawToken);
		RefreshToken current = refreshTokenRepository.findByTokenHash(tokenHash)
				.orElseThrow(InvalidRefreshTokenException::new);
		if (!current.getExpiresAt().isAfter(now)) {
			throw new InvalidRefreshTokenException();
		}

		UUID userId = current.getUser().getId();
		// Only one concurrent rotation can consume this token.
		int deleted = refreshTokenRepository.deleteActiveToken(tokenHash, now);
		if (deleted != 1) {
			throw new InvalidRefreshTokenException();
		}
		User user = userRepository.findById(userId).orElseThrow(InvalidRefreshTokenException::new);
		return persistToken(user);
	}

	/** Remove the refresh token if it belongs to the authenticated user. */
	@Transactional
	public void revoke(String rawToken, UUID authenticatedUserId) {
		if (rawToken == null || rawToken.isBlank()) {
			return;
		}
		String tokenHash = hash(rawToken);
		refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
			if (!token.getUser().getId().equals(authenticatedUserId)) {
				throw new InvalidRefreshTokenException();
			}
			refreshTokenRepository.revokeTokenForUser(tokenHash, authenticatedUserId);
		});
	}

	/** Remove expired refresh tokens and return the number deleted. */
	@Transactional
	public int deleteExpired(Instant now) {
		return refreshTokenRepository.deleteExpired(now);
	}

	private RefreshTokenGrant persistToken(User user) {
		String rawToken = generateToken();
		RefreshToken token = new RefreshToken(user, hash(rawToken), Instant.now().plus(lifetime));
		refreshTokenRepository.saveAndFlush(token);
		return new RefreshTokenGrant(user, rawToken);
	}

	private static String generateToken() {
		byte[] bytes = new byte[32];
		SECURE_RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String hash(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
					.digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable.", exception);
		}
	}
}
