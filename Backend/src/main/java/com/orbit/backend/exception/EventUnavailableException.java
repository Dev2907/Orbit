package com.orbit.backend.exception;

public class EventUnavailableException extends RuntimeException {
	public EventUnavailableException() {
		super("Choose an available event from your calendar.");
	}
}
