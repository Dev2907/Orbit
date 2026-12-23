package com.orbit.backend.service;

import com.orbit.backend.entity.User;
import com.orbit.backend.repository.UserRepository;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

/** Provides the authenticated account identity to protected controllers and services. */
@Service
public class AuthorizationService {

	private final UserRepository userRepository;

	public AuthorizationService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	/** Read the authenticated user ID from the security context. */
	public UUID requireCurrentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication) || !authentication.isAuthenticated()) {
			throw new AccessDeniedException("An authenticated user is required.");
		}
		try {
			return UUID.fromString(jwtAuthentication.getToken().getSubject());
		}
		catch (IllegalArgumentException exception) {
			throw new AccessDeniedException("The authenticated token has an invalid user identifier.");
		}
	}

	/** Load the authenticated user or reject the request. */
	public User requireCurrentUser() {
		return userRepository.findById(requireCurrentUserId())
				.orElseThrow(() -> new AccessDeniedException("The authenticated account no longer exists."));
	}
}
