package com.orbit.backend.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.orbit.backend.dto.AuthTokenResponse;
import com.orbit.backend.dto.AuthenticatedUserResponse;
import com.orbit.backend.entity.User;
@Service
public class AccessTokenService {

	private final JwtEncoder jwtEncoder;
	private final String issuer;
	private final String audience;
	private final Duration lifetime;

	public AccessTokenService(
			JwtEncoder jwtEncoder,
			@Value("${orbit.security.jwt.issuer}") String issuer,
			@Value("${orbit.security.jwt.audience}") String audience,
			@Value("${orbit.security.jwt.access-token-ttl}") Duration lifetime) {
		this.jwtEncoder = jwtEncoder;
		this.issuer = issuer;
		this.audience = audience;
		this.lifetime = lifetime;
	}

	public AuthTokenResponse createResponse(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(issuer)
				.subject(user.getId().toString())
				.audience(List.of(audience))
				.issuedAt(now)
				.expiresAt(now.plus(lifetime))
				.id(UUID.randomUUID().toString())
				.claim("email", user.getEmail())
				.claim("username", user.getUsername())
				.build();
		String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
		return new AuthTokenResponse(accessToken, "Bearer", lifetime.toSeconds(),
				new AuthenticatedUserResponse(user.getId(), user.getEmail(), user.getUsername()));
	}
}
