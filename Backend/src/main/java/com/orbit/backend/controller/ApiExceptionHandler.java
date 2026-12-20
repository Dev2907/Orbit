package com.orbit.backend.controller;

import com.orbit.backend.dto.ApiErrorResponse;
import com.orbit.backend.exception.AccountAlreadyExistsException;
import com.orbit.backend.exception.EventUnavailableException;
import com.orbit.backend.exception.EventTimeRangeException;
import com.orbit.backend.exception.InvalidAuthOriginException;
import com.orbit.backend.exception.InvalidCredentialsException;
import com.orbit.backend.exception.InvalidRefreshTokenException;
import com.orbit.backend.exception.TaskUnavailableException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(AccountAlreadyExistsException.class)
	public ResponseEntity<ApiErrorResponse> handleAccountAlreadyExists(AccountAlreadyExistsException exception) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(new ApiErrorResponse("ACCOUNT_IDENTIFIER_IN_USE", exception.getMessage(), Map.of()));
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException exception) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
				.body(new ApiErrorResponse("AUTHENTICATION_FAILED", "Invalid email/username or password.", Map.of()));
	}

	@ExceptionHandler(InvalidRefreshTokenException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidRefreshToken(InvalidRefreshTokenException exception) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
				.body(new ApiErrorResponse("REFRESH_TOKEN_INVALID", "Refresh token is invalid or expired.", Map.of()));
	}

	@ExceptionHandler(InvalidAuthOriginException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidAuthOrigin(InvalidAuthOriginException exception) {
		return ResponseEntity.status(HttpStatus.FORBIDDEN)
				.body(new ApiErrorResponse("ORIGIN_NOT_ALLOWED", "This request origin is not allowed.", Map.of()));
	}

	@ExceptionHandler(EventUnavailableException.class)
	public ResponseEntity<ApiErrorResponse> handleEventUnavailable(EventUnavailableException exception) {
		return ResponseEntity.badRequest()
				.body(new ApiErrorResponse("EVENT_UNAVAILABLE", exception.getMessage(), Map.of("eventId", exception.getMessage())));
	}

	@ExceptionHandler(EventTimeRangeException.class)
	public ResponseEntity<ApiErrorResponse> handleEventTimeRange(EventTimeRangeException exception) {
		return ResponseEntity.badRequest()
				.body(new ApiErrorResponse("INVALID_EVENT_TIME_RANGE", exception.getMessage(), Map.of("endsAt", exception.getMessage())));
	}

	@ExceptionHandler(TaskUnavailableException.class)
	public ResponseEntity<ApiErrorResponse> handleTaskUnavailable(TaskUnavailableException exception) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
				.body(new ApiErrorResponse("ITEM_UNAVAILABLE", "The requested item is unavailable.", Map.of()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		exception.getBindingResult().getFieldErrors().forEach(error ->
				fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

		return ResponseEntity.badRequest()
				.body(new ApiErrorResponse("VALIDATION_FAILED", "Check the submitted fields.", fieldErrors));
	}
}
