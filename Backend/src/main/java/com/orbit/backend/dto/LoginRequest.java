package com.orbit.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record LoginRequest(
		@NotBlank(message = "Enter your email or username.")
		@Size(max = 254, message = "Email or username is too long.")
		String identifier,

		@NotBlank(message = "Enter your password.")
		@Size(max = 128, message = "Password is too long.")
		String password
) {
	public LoginRequest {
		identifier = identifier == null ? null : identifier.trim();
	}

	@Override
	public String toString() {
		return "LoginRequest[identifier=" + identifier + ", password=[REDACTED]]";
	}
}
