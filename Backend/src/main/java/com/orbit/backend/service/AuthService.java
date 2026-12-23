package com.orbit.backend.service;

import java.util.Locale;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.orbit.backend.dto.AuthenticationSession;
import com.orbit.backend.dto.LoginRequest;
import com.orbit.backend.dto.RefreshTokenGrant;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.InvalidCredentialsException;
import com.orbit.backend.repository.UserRepository;
@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final String dummyPasswordHash;
	private final RefreshTokenService refreshTokenService;
	private final AccessTokenService accessTokenService;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			RefreshTokenService refreshTokenService,
			AccessTokenService accessTokenService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.refreshTokenService = refreshTokenService;
		this.accessTokenService = accessTokenService;
		this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	public AuthenticationSession login(LoginRequest request) {
		String identifier = request.identifier();
		User user = userRepository.findByEmailIgnoreCase(identifier.toLowerCase(Locale.ROOT))
				.or(() -> userRepository.findByUsernameIgnoreCase(identifier))
				.orElse(null);
		String storedHash = user == null ? dummyPasswordHash : user.getPasswordHash();
		boolean passwordMatches = passwordEncoder.matches(request.password(), storedHash);
		if (user == null || !passwordMatches) {
			throw new InvalidCredentialsException();
		}

		RefreshTokenGrant refreshGrant = refreshTokenService.issue(user);
		return new AuthenticationSession(accessTokenService.createResponse(user), refreshGrant.rawToken());
	}

	public AuthenticationSession refresh(String rawRefreshToken) {
		RefreshTokenGrant grant = refreshTokenService.rotate(rawRefreshToken);
		return new AuthenticationSession(accessTokenService.createResponse(grant.user()), grant.rawToken());
	}

	public void logout(String rawRefreshToken, UUID authenticatedUserId) {
		refreshTokenService.revoke(rawRefreshToken, authenticatedUserId);
	}
}
