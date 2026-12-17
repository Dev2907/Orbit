package com.orbit.backend.auth;

import com.orbit.backend.dto.SignupRequest;
import com.orbit.backend.dto.SignupResponse;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.AccountAlreadyExistsException;
import com.orbit.backend.repository.UserRepository;
import com.orbit.backend.service.SignupService;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class SignupServiceIntegrationTests {

	@Autowired
	private SignupService signupService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void signupPersistsUserWithHashedPasswordAndNormalizedEmail() {
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		String rawPassword = "orbit-signup-test-password";
		SignupRequest request = new SignupRequest(
				"  Signup-" + suffix + "@example.com ", "Orbit_" + suffix, rawPassword, true);

		SignupResponse response = signupService.signup(request);

		User savedUser = userRepository.findById(response.id()).orElseThrow();
		assertEquals("signup-" + suffix + "@example.com", savedUser.getEmail());
		assertEquals("Orbit_" + suffix, response.username());
		assertNotNull(savedUser.getCreatedAt());
		assertNotNull(savedUser.getUpdatedAt());
		assertNotEquals(rawPassword, savedUser.getPasswordHash());
		assertTrue(passwordEncoder.matches(rawPassword, savedUser.getPasswordHash()));
	}

	@Test
	void signupTreatsUsernamesAsCaseInsensitive() {
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		String username = "Orbit_" + suffix;
		signupService.signup(new SignupRequest("first-" + suffix + "@example.com", username,
				"orbit-signup-test-password", true));

		assertThrows(AccountAlreadyExistsException.class, () -> signupService.signup(
				new SignupRequest("second-" + suffix + "@example.com", username.toLowerCase(),
						"orbit-signup-test-password", true)));
	}
}
