package com.orbit.backend.controller;

import com.orbit.backend.dto.EventOptionResponse;
import com.orbit.backend.dto.EventCreateRequest;
import com.orbit.backend.dto.EventResponse;
import com.orbit.backend.dto.EventListResponse;
import com.orbit.backend.dto.SidebarCountsResponse;
import com.orbit.backend.entity.User;
import java.util.UUID;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.EventService;
import jakarta.validation.Valid;
import java.util.List;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import com.orbit.backend.service.ScheduleCountService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
	private final ScheduleCountService scheduleCountService;

	public EventController(EventService eventService, AuthorizationService authorizationService,
			ScheduleCountService scheduleCountService) {
		this.eventService = eventService;
		this.authorizationService = authorizationService;
		this.scheduleCountService = scheduleCountService;
	}

	@GetMapping("/selectable")
	public List<EventOptionResponse> selectable(@RequestParam String query) {
		User user = authorizationService.requireCurrentUser();
		return eventService.searchAvailableEvents(user, query);
	}

	@GetMapping
	public EventListResponse list(@RequestParam(defaultValue = "") String query,
			@RequestParam(defaultValue = "all") String status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "upcoming") String sort,
			@RequestParam(defaultValue = "") String dateFrom,
			@RequestParam(defaultValue = "") String dateTo) {
		if (page < 0 || size < 1 || size > 50 || query.length() > 120
				|| !List.of("all", "upcoming", "past").contains(status)
				|| !List.of("upcoming", "recent").contains(sort)) {
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event list parameters");
		}
		LocalDate from = parseDate(dateFrom);
		LocalDate to = parseDate(dateTo);
		if ((from == null) != (to == null) || (from != null && to.isBefore(from))) {
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event date range");
		}
		return eventService.list(authorizationService.requireCurrentUser(), query, status, page, size, sort, from, to);
	}

	@GetMapping("/sidebar-counts")
	public SidebarCountsResponse sidebarCounts() {
		return scheduleCountService.getCounts(authorizationService.requireCurrentUser());
	}

	private LocalDate parseDate(String value) {
		if (value.isBlank()) return null;
		try { return LocalDate.parse(value); }
		catch (DateTimeParseException exception) {
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event date", exception);
		}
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

	@DeleteMapping("/{eventId}")
	public ResponseEntity<Void> delete(@PathVariable UUID eventId) {
		eventService.delete(eventId, authorizationService.requireCurrentUser());
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{eventId}/archive")
	public ResponseEntity<Void> archive(@PathVariable UUID eventId) {
		eventService.archive(eventId, authorizationService.requireCurrentUser());
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{eventId}/restore")
	public ResponseEntity<Void> restore(@PathVariable UUID eventId) {
		eventService.restore(eventId, authorizationService.requireCurrentUser());
		return ResponseEntity.noContent().build();
	}
}
