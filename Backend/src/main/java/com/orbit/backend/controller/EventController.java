package com.orbit.backend.controller;

import com.orbit.backend.dto.EventOptionResponse;
import com.orbit.backend.dto.EventCreateRequest;
import com.orbit.backend.dto.EventResponse;
import com.orbit.backend.entity.User;
import java.util.UUID;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.EventService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
public class EventController {

	private final EventService eventService;
	private final AuthorizationService authorizationService;

	public EventController(EventService eventService, AuthorizationService authorizationService) {
		this.eventService = eventService;
		this.authorizationService = authorizationService;
	}

	@GetMapping("/selectable")
	public List<EventOptionResponse> selectable(@RequestParam String query) {
		User user = authorizationService.requireCurrentUser();
		return eventService.searchAvailableEvents(user, query);
	}

	@PostMapping
	public ResponseEntity<EventResponse> create(@Valid @RequestBody EventCreateRequest request) {
		User user = authorizationService.requireCurrentUser();
		return ResponseEntity.status(HttpStatus.CREATED).body(eventService.create(request, user));
	}

	@GetMapping("/{eventId}")
	public EventResponse get(@PathVariable UUID eventId) {
		User user = authorizationService.requireCurrentUser();
		return eventService.get(eventId, user);
	}

	@PutMapping("/{eventId}")
	public EventResponse update(@PathVariable UUID eventId, @Valid @RequestBody EventCreateRequest request) {
		User user = authorizationService.requireCurrentUser();
		return eventService.update(eventId, request, user);
	}
}
