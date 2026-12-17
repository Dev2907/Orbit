package com.orbit.backend.exception;

public class InvalidCredentialsException extends RuntimeException {

	public InvalidCredentialsException() {
		super("Email or username and password do not match.");
	}
}
