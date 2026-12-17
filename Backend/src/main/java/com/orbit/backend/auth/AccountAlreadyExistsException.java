package com.orbit.backend.auth;

public class AccountAlreadyExistsException extends RuntimeException {

	public AccountAlreadyExistsException() {
		super("Email or username is already in use.");
	}
}
