package com.orbit.backend.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
		@NotBlank(message = "Enter your email address.")
		@Email(message = "Enter a valid email address.")
		@Size(max = 254, message = "Email must be 254 characters or fewer.")
		String email,

		@NotBlank(message = "Choose a username.")
		@Pattern(regexp = "^[A-Za-z0-9_]{3,30}$", message = "Use 3–30 letters, numbers, or underscores for the username.")
		String username,

		@NotBlank(message = "Create a password.")
		@Size(min = 12, max = 128, message = "Password must be between 12 and 128 characters.")
		String password,

		@AssertTrue(message = "Accept the terms and privacy policy to continue.")
		boolean acceptedTerms
) {
	public SignupRequest {
		email = email == null ? null : email.trim();
		username = username == null ? null : username.trim();
	}

	@Override
	public String toString() {
		return "SignupRequest[email=" + email + ", username=" + username
				+ ", password=[REDACTED], acceptedTerms=" + acceptedTerms + "]";
	}
}
