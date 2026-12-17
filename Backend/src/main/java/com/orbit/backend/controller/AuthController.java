package com.orbit.backend.controller;

import com.orbit.backend.dto.AuthTokenResponse;
import com.orbit.backend.dto.AuthenticationSession;
import com.orbit.backend.dto.AuthenticatedUserResponse;
import com.orbit.backend.dto.LoginRequest;
import com.orbit.backend.dto.SignupRequest;
import com.orbit.backend.dto.SignupResponse;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.InvalidAuthOriginException;
import com.orbit.backend.service.AuthService;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.SignupService;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final SignupService signupService;
	private final AuthService authService;
	private final AuthorizationService authorizationService;
	private final Duration refreshTokenLifetime;
	private final boolean secureRefreshCookie;
	private final Set<String> allowedOrigins;

	public AuthController(
			SignupService signupService,
			AuthService authService,
			AuthorizationService authorizationService,
			@Value("${orbit.security.refresh-token-ttl}") Duration refreshTokenLifetime,
			@Value("${orbit.security.refresh-cookie-secure:false}") boolean secureRefreshCookie,
			@Value("${orbit.security.allowed-origins:http://localhost:4200}") String allowedOrigins) {
		this.signupService = signupService;
		this.authService = authService;
		this.authorizationService = authorizationService;
		this.refreshTokenLifetime = refreshTokenLifetime;
		this.secureRefreshCookie = secureRefreshCookie;
		this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
				.map(String::trim).filter(origin -> !origin.isEmpty()).collect(Collectors.toUnmodifiableSet());
	}

	@PostMapping("/signup")
	public ResponseEntity<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(signupService.signup(request));
	}

	@PostMapping("/login")
	public ResponseEntity<AuthTokenResponse> login(
			@Valid @RequestBody LoginRequest request,
			@RequestHeader(name = "Origin", required = false) String origin) {
		assertAllowedOrigin(origin);
		AuthenticationSession session = authService.login(request);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
				.body(session.response());
	}

	@PostMapping("/refresh")
	public ResponseEntity<AuthTokenResponse> refresh(
			@CookieValue(name = "orbit_refresh", required = false) String refreshToken,
			@RequestHeader(name = "Origin", required = false) String origin) {
		assertAllowedOrigin(origin);
		AuthenticationSession session = authService.refresh(refreshToken);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken()).toString())
				.body(session.response());
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@CookieValue(name = "orbit_refresh", required = false) String refreshToken,
			@RequestHeader(name = "Origin", required = false) String origin) {
		assertAllowedOrigin(origin);
		UUID userId = authorizationService.requireCurrentUserId();
		authService.logout(refreshToken, userId);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
				.build();
	}

	@GetMapping("/me")
	public AuthenticatedUserResponse me() {
		User user = authorizationService.requireCurrentUser();
		return new AuthenticatedUserResponse(user.getId(), user.getEmail(), user.getUsername());
	}

	private ResponseCookie refreshCookie(String value) {
		return ResponseCookie.from("orbit_refresh", value)
				.httpOnly(true)
				.secure(secureRefreshCookie)
				.sameSite("Strict")
				.path("/api/auth")
				.maxAge(refreshTokenLifetime)
				.build();
	}

	private ResponseCookie expiredRefreshCookie() {
		return ResponseCookie.from("orbit_refresh", "")
				.httpOnly(true)
				.secure(secureRefreshCookie)
				.sameSite("Strict")
				.path("/api/auth")
				.maxAge(Duration.ZERO)
				.build();
	}

	private void assertAllowedOrigin(String origin) {
		if (origin != null && !allowedOrigins.contains(origin)) {
			throw new InvalidAuthOriginException();
		}
	}
}
