package com.orbit.backend.exception;

public class AccountAlreadyExistsException extends RuntimeException {

	public AccountAlreadyExistsException() {
		super("Email or username is already in use.");
	}
}
