package com.orbit.backend.auth;

import com.orbit.backend.controller.ApiExceptionHandler;
import com.orbit.backend.controller.AuthController;
import com.orbit.backend.dto.SignupRequest;
import com.orbit.backend.dto.SignupResponse;
import com.orbit.backend.service.AuthService;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.SignupService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({ApiExceptionHandler.class, AuthControllerTests.StubSignupServiceConfiguration.class})
class AuthControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void validSignupReturnsCreatedAndOnlyPublicUserFields() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"email":"dev@example.com","username":"orbit_dev","password":"a-long-test-password","acceptedTerms":true}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").exists())
				.andExpect(jsonPath("$.email").value("dev@example.com"))
				.andExpect(jsonPath("$.username").value("orbit_dev"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.password").doesNotExist());
	}

	@Test
	void invalidSignupReturnsFieldErrors() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"email":"not-an-email","username":"ab","password":"short","acceptedTerms":false}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.fieldErrors.email").exists())
				.andExpect(jsonPath("$.fieldErrors.username").exists())
				.andExpect(jsonPath("$.fieldErrors.password").exists())
				.andExpect(jsonPath("$.fieldErrors.acceptedTerms").exists());
	}

	@TestConfiguration
	static class StubSignupServiceConfiguration {

		@Bean
		AuthService authService() {
			return Mockito.mock(AuthService.class);
		}

		@Bean
		AuthorizationService authorizationService() {
			return Mockito.mock(AuthorizationService.class);
		}

		@Bean
		SignupService signupService() {
			return new SignupService(null, null) {
				@Override
				public SignupResponse signup(SignupRequest request) {
					return new SignupResponse(UUID.randomUUID(), request.email(), request.username(), Instant.parse("2026-12-17T00:00:00Z"));
				}
			};
		}
	}
}
