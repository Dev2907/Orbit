package com.orbit.backend.exception;

public class TaskUnavailableException extends RuntimeException {
	public TaskUnavailableException() {
		super("The task is unavailable.");
	}
}
