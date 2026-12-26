package com.orbit.backend.service;

import com.orbit.backend.dto.EventOptionResponse;
import com.orbit.backend.dto.EventCreateRequest;
import com.orbit.backend.dto.EventResponse;
import com.orbit.backend.dto.EventListResponse;
import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.EventLink;
import com.orbit.backend.entity.EventTag;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Tag;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.EventTimeRangeException;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.EventLinkRepository;
import com.orbit.backend.repository.EventTagRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskRepository;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

@Service
public class EventService {

	private final OrbitCalendarRepository calendarRepository;
	private final CalendarMembershipRepository membershipRepository;
	private final EventRepository eventRepository;
	private final EventLinkRepository eventLinkRepository;
	private final EventTagRepository eventTagRepository;
	private final TagRepository tagRepository;
	private final TaskRepository taskRepository;
	private final ReminderJobService reminderJobService;
	private final ZoneId applicationZone;

	public EventService(
			OrbitCalendarRepository calendarRepository,
			CalendarMembershipRepository membershipRepository,
			EventRepository eventRepository,
			EventLinkRepository eventLinkRepository,
			EventTagRepository eventTagRepository,
			TagRepository tagRepository,
			TaskRepository taskRepository,
			ReminderJobService reminderJobService,
			@Value("${orbit.calendar.time-zone:Asia/Kolkata}") String configuredTimeZone) {
		this.calendarRepository = calendarRepository;
		this.membershipRepository = membershipRepository;
		this.eventRepository = eventRepository;
		this.eventLinkRepository = eventLinkRepository;
		this.eventTagRepository = eventTagRepository;
		this.tagRepository = tagRepository;
		this.taskRepository = taskRepository;
		this.reminderJobService = reminderJobService;
		this.applicationZone = ZoneId.of(configuredTimeZone);
	}

	/** Create an event in the user’s calendar. */
	@Transactional
	public EventResponse create(EventCreateRequest request, User user) {
		if (!request.endsAt().isAfter(request.startsAt())) {
			throw new EventTimeRangeException();
		}

		OrbitCalendar calendar = calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId())
				.orElseGet(() -> createPersonalCalendar(user));
		Event event = eventRepository.save(new Event(
				calendar,
				user,
				request.name(),
				request.details() == null || request.details().isBlank() ? null : request.details(),
				request.startsAt(),
				request.endsAt(),
				request.remindBeforeMinutes()));
		reminderJobService.syncEvent(event);

		List<EventLink> links = request.links().stream()
				.map(link -> new EventLink(event, link.label(), link.url()))
				.toList();
		List<EventLink> savedLinks = eventLinkRepository.saveAll(links);

		Map<String, Tag> calendarTagsByName = new LinkedHashMap<>();
		for (String requestedTag : request.tags()) {
			String normalizedName = requestedTag.trim();
			String lookupKey = normalizedName.toLowerCase(Locale.ROOT);
			Tag tag = calendarTagsByName.get(lookupKey);
			if (tag == null) {
				tag = tagRepository.findByCalendar_IdAndNameIgnoreCase(calendar.getId(), normalizedName)
						.orElseGet(() -> tagRepository.save(new Tag(calendar, normalizedName)));
				calendarTagsByName.put(lookupKey, tag);
			}
			eventTagRepository.save(new EventTag(event.getId(), tag.getId(), calendar.getId()));
		}

		List<Task> savedPrepTasks = taskRepository.saveAll(request.prepTasks().stream()
				.map(prepTask -> new Task(
						calendar,
						user,
						event.getId(),
						prepTask.name(),
						null,
						null,
						null,
						2,
						Boolean.TRUE.equals(prepTask.completed())))
				.toList());

		List<EventResponse.EventLinkResponse> linkResponses = savedLinks.stream()
				.map(link -> new EventResponse.EventLinkResponse(link.getId(), link.getLabel(), link.getUrl()))
				.toList();
		List<String> tagNames = calendarTagsByName.values().stream().map(Tag::getName).toList();
		List<EventResponse.PreparationTaskResponse> prepTaskResponses = savedPrepTasks.stream()
				.map(task -> new EventResponse.PreparationTaskResponse(
						task.getId(), task.getName(), "COMPLETED".equals(task.getStatus())))
				.toList();

		return toResponse(event, calendar.getId(), tagNames, linkResponses, prepTaskResponses);
}

	/** Update an event owned by the user. */
	@Transactional
	public EventResponse update(java.util.UUID eventId, EventCreateRequest request, User user) {
		if (!request.endsAt().isAfter(request.startsAt())) {
			throw new EventTimeRangeException();
		}
		Event event = eventRepository.findByIdAndCalendar_Owner_Id(eventId, user.getId())
				.orElseThrow(com.orbit.backend.exception.EventUnavailableException::new);
		event.update(
				request.name(),
				request.details() == null || request.details().isBlank() ? null : request.details(),
				request.startsAt(), request.endsAt(), request.remindBeforeMinutes());
		eventRepository.saveAndFlush(event);
		reminderJobService.syncEvent(event);

		eventLinkRepository.deleteAllByEventId(eventId);
		List<EventLink> savedLinks = eventLinkRepository.saveAll(request.links().stream()
				.map(link -> new EventLink(event, link.label(), link.url()))
				.toList());

		eventTagRepository.deleteAllByEventId(eventId);
		Map<String, Tag> calendarTagsByName = new LinkedHashMap<>();
		for (String requestedTag : request.tags()) {
			String normalizedName = requestedTag.trim();
			String lookupKey = normalizedName.toLowerCase(Locale.ROOT);
			Tag tag = calendarTagsByName.get(lookupKey);
			if (tag == null) {
				tag = tagRepository.findByCalendar_IdAndNameIgnoreCase(event.getCalendar().getId(), normalizedName)
						.orElseGet(() -> tagRepository.save(new Tag(event.getCalendar(), normalizedName)));
				calendarTagsByName.put(lookupKey, tag);
			}
			eventTagRepository.save(new EventTag(eventId, tag.getId(), event.getCalendar().getId()));
		}

		List<EventResponse.PreparationTaskResponse> prepTaskResponses = request.prepTasks().stream().map(prepTask -> {
			Task task;
			if (prepTask.id() == null) {
				task = taskRepository.save(new Task(event.getCalendar(), user, eventId, prepTask.name(), null, null, null, 2,
						Boolean.TRUE.equals(prepTask.completed())));
			} else {
				task = taskRepository.findByIdAndEventIdAndCreatedBy_IdAndArchivedAtIsNull(prepTask.id(), eventId, user.getId())
						.orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
				task.updatePreparation(prepTask.name(), Boolean.TRUE.equals(prepTask.completed()));
			}
			return new EventResponse.PreparationTaskResponse(task.getId(), task.getName(), "COMPLETED".equals(task.getStatus()));
		}).toList();

		List<EventResponse.EventLinkResponse> linkResponses = savedLinks.stream()
				.map(link -> new EventResponse.EventLinkResponse(link.getId(), link.getLabel(), link.getUrl()))
				.toList();
		return toResponse(event, event.getCalendar().getId(), calendarTagsByName.values().stream().map(Tag::getName).toList(),
				linkResponses, prepTaskResponses);
}

	/** Search active events available to the user for linking. */
	@Transactional(readOnly = true)
	public List<EventOptionResponse> searchAvailableEvents(User user, String query) {
		String normalizedQuery = query == null ? "" : query.trim();
		if (normalizedQuery.isEmpty()) {
			return List.of();
		}
		String searchTerm = normalizedQuery.length() > 100 ? normalizedQuery.substring(0, 100) : normalizedQuery;
		return calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId())
				.map(calendar -> eventRepository.searchSelectableEvents(calendar.getId(), searchTerm).stream()
						.map(event -> new EventOptionResponse(
							event.getId(), event.getName(), event.getStartsAt(), event.getEndsAt()))
						.toList())
				.orElseGet(List::of);
	}

	/** Return a filtered, sorted page of the user’s events. */
	@Transactional(readOnly = true)
	public EventListResponse list(User user, String query, String status, int page, int size, String sort,
			LocalDate rangeFrom, LocalDate rangeTo) {
		String selectedStatus = status.toLowerCase(Locale.ROOT);
		ArchivedSearch filter = ArchivedSearch.parse(query);
		String normalizedQuery = filter.query();
		Instant now = Instant.now();
		Instant rangeStart = rangeFrom == null ? null : rangeFrom.atStartOfDay(applicationZone).toInstant();
		Instant rangeEnd = rangeTo == null ? null : rangeTo.plusDays(1).atStartOfDay(applicationZone).toInstant();
		Sort ordering = "recent".equalsIgnoreCase(sort)
				? Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
				: Sort.by(Sort.Order.asc("startsAt"), Sort.Order.desc("createdAt"));
		PageRequest pageRequest = PageRequest.of(page, size, ordering);
		if (calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId()).isEmpty()) {
			return new EventListResponse(List.of(), 0, 0, 0, 0, page, size);
		}
		Page<Event> result = rangeStart == null
				? eventRepository.searchByStatus(user.getId(), normalizedQuery, selectedStatus, filter.archived(), now, pageRequest)
				: eventRepository.searchByRange(user.getId(), normalizedQuery, selectedStatus, filter.archived(), now,
						rangeStart, rangeEnd, pageRequest);
		List<UUID> ids = result.getContent().stream().map(Event::getId).toList();
		Map<UUID, List<String>> tags = new HashMap<>();
		if (!ids.isEmpty()) {
			for (Object[] row : eventTagRepository.findTagNamesByEventIds(ids)) {
				tags.computeIfAbsent((UUID) row[0], ignored -> new ArrayList<>()).add((String) row[1]);
			}
		}
		List<EventListResponse.EventItem> items = result.getContent().stream()
				.map(event -> new EventListResponse.EventItem(event.getId(), event.getName(), event.getStartsAt(),
						event.getEndsAt(), tags.getOrDefault(event.getId(), List.of()), event.getArchivedAt() != null,
						event.getRemindBeforeMinutes()))
				.toList();
		EventRepository.EventCounts counts = eventRepository.countEvents(user.getId(), now, filter.archived());
		return new EventListResponse(items, result.getTotalElements(), counts.getAllCount(),
				counts.getUpcomingCount(), counts.getPastCount(), page, size);
	}

	@Transactional(readOnly = true)
	public EventResponse get(java.util.UUID eventId, User user) {
		Event event = eventRepository.findByIdAndCalendar_Owner_Id(eventId, user.getId())
				.orElseThrow(com.orbit.backend.exception.EventUnavailableException::new);
		List<EventLink> links = eventLinkRepository.findAllByEventIdOrderByCreatedAtAsc(eventId);
		List<EventResponse.PreparationTaskResponse> prepTasks = taskRepository
				.findAllByEventIdAndCreatedBy_IdAndArchivedAtIsNullOrderByCreatedAtAsc(eventId, user.getId())
				.stream()
				.map(task -> new EventResponse.PreparationTaskResponse(
						task.getId(), task.getName(), "COMPLETED".equals(task.getStatus())))
				.toList();
		List<EventResponse.EventLinkResponse> linkResponses = links.stream()
				.map(link -> new EventResponse.EventLinkResponse(link.getId(), link.getLabel(), link.getUrl()))
				.toList();
		return toResponse(event, event.getCalendar().getId(), eventTagRepository.findTagNamesByEventId(eventId),
				linkResponses, prepTasks);
	}

	@Transactional
	public void archive(UUID eventId, User user) {
		Event event = eventRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(eventId, user.getId())
				.orElseThrow(com.orbit.backend.exception.EventUnavailableException::new);
		event.archive(Instant.now());
		reminderJobService.syncEvent(event);
	}

	@Transactional
	public void restore(UUID eventId, User user) {
		Event event = eventRepository.findByIdAndCalendar_Owner_Id(eventId, user.getId())
				.orElseThrow(com.orbit.backend.exception.EventUnavailableException::new);
		if (event.getArchivedAt() == null) throw new com.orbit.backend.exception.EventUnavailableException();
		event.restore();
		reminderJobService.syncEvent(event);
	}

	@Transactional
	public void delete(UUID eventId, User user) {
		Event event = eventRepository.findByIdAndCalendar_Owner_Id(eventId, user.getId())
				.orElseThrow(com.orbit.backend.exception.EventUnavailableException::new);
		// The database clears event_id on linked tasks and cascades links and tag associations.
		eventRepository.delete(event);
	}

	private EventResponse toResponse(
			Event event,
			java.util.UUID calendarId,
			List<String> tags,
			List<EventResponse.EventLinkResponse> links,
			List<EventResponse.PreparationTaskResponse> prepTasks) {
		return new EventResponse(
				event.getId(),
				calendarId,
				event.getName(),
				event.getDetails(),
				event.getStartsAt(),
				event.getEndsAt(),
				event.getRemindBeforeMinutes(),
				tags,
				links,
				prepTasks,
				event.getCreatedAt(),
				event.getUpdatedAt());
	}

	private OrbitCalendar createPersonalCalendar(User user) {
		OrbitCalendar calendar = calendarRepository.save(new OrbitCalendar(user, "Personal", applicationZone.getId()));
		membershipRepository.save(new CalendarMembership(calendar.getId(), user.getId(), "OWNER"));
		return calendar;
	}
}
