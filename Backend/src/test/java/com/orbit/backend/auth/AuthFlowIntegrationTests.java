package com.orbit.backend.auth;

import com.orbit.backend.entity.User;
import com.orbit.backend.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthFlowIntegrationTests {

	private static final String PASSWORD = "orbit-auth-integration-password";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void loginByUsernameIssuesAccessTokenAndHttpOnlyRefreshCookie() throws Exception {
		User user = createUser();

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"identifier":"%s","password":"%s"}
						""".formatted(user.getUsername(), PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresInSeconds").value(900))
				.andExpect(jsonPath("$.user.id").value(user.getId().toString()))
				.andExpect(cookie().httpOnly("orbit_refresh", true))
				.andReturn();

		String responseBody = loginResult.getResponse().getContentAsString();
		String accessToken = responseBody.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
		Cookie refreshCookie = loginResult.getResponse().getCookie("orbit_refresh");
		assertNotNull(refreshCookie);
		assertTrue(loginResult.getResponse().getHeader("Set-Cookie").contains("SameSite=Strict"));
		assertEquals("/api/auth", refreshCookie.getPath());
		assertTrue(!loginResult.getResponse().getContentAsString().contains(refreshCookie.getValue()));

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(user.getId().toString()))
				.andExpect(jsonPath("$.username").value(user.getUsername()));
	}

	@Test
	void refreshReplacesTheActiveTokenAndRejectsTheOldToken() throws Exception {
		MvcResult login = login(createUser());
		Cookie originalRefreshCookie = login.getResponse().getCookie("orbit_refresh");

		MvcResult refresh = mockMvc.perform(post("/api/auth/refresh")
					.cookie(originalRefreshCookie)
					.header("Origin", "http://localhost:4200"))
				.andExpect(status().isOk())
				.andReturn();

		Cookie rotatedCookie = refresh.getResponse().getCookie("orbit_refresh");
		assertNotNull(rotatedCookie);
		assertNotEquals(originalRefreshCookie.getValue(), rotatedCookie.getValue());

		mockMvc.perform(post("/api/auth/refresh")
					.cookie(originalRefreshCookie)
					.header("Origin", "http://localhost:4200"))
				.andExpect(status().isUnauthorized());

		MvcResult nextRefresh = mockMvc.perform(post("/api/auth/refresh")
					.cookie(rotatedCookie)
					.header("Origin", "http://localhost:4200"))
				.andExpect(status().isOk())
				.andReturn();
		assertNotEquals(rotatedCookie.getValue(), nextRefresh.getResponse().getCookie("orbit_refresh").getValue());
	}

	@Test
	void protectedEndpointRejectsMissingAndInvalidAccessTokens() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void loginDoesNotRevealWhetherIdentifierExists() throws Exception {
		String responseBody = mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"identifier":"missing-user","password":"%s"}
						""".formatted(PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"))
				.andReturn().getResponse().getContentAsString();

		assertTrue(responseBody.contains("Invalid email/username or password."));
	}

	@Test
	void logoutRevokesTheRefreshTokenFamily() throws Exception {
		MvcResult login = login(createUser());
		Cookie refreshCookie = login.getResponse().getCookie("orbit_refresh");
		String body = login.getResponse().getContentAsString();
		String accessToken = body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");

		mockMvc.perform(post("/api/auth/logout")
					.cookie(refreshCookie)
					.header("Authorization", "Bearer " + accessToken)
					.header("Origin", "http://localhost:4200"))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/auth/refresh")
					.cookie(refreshCookie)
					.header("Origin", "http://localhost:4200"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void authEndpointsRejectAnUnlistedBrowserOrigin() throws Exception {
		mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.header("Origin", "https://untrusted.example")
					.content("""
						{"identifier":"nobody","password":"%s"}
						""".formatted(PASSWORD)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ORIGIN_NOT_ALLOWED"));
	}

	private User createUser() {
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		return userRepository.saveAndFlush(new User(
				"auth-" + suffix + "@example.com",
				"Auth_" + suffix,
				passwordEncoder.encode(PASSWORD)));
	}

	private MvcResult login(User user) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"identifier":"%s","password":"%s"}
						""".formatted(user.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn();
	}
}
