package com.orbit.backend.exception;

public class InvalidAuthOriginException extends RuntimeException {

	public InvalidAuthOriginException() {
		super("This request origin is not allowed.");
	}
}
