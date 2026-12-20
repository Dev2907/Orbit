package com.orbit.backend.exception;

public class EventTimeRangeException extends RuntimeException {
	public EventTimeRangeException() {
		super("The event end must be after its start.");
	}
}
