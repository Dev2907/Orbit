package com.orbit.backend.service;

import com.orbit.backend.dto.EventOptionResponse;
import com.orbit.backend.dto.EventCreateRequest;
import com.orbit.backend.dto.EventResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {

	private final OrbitCalendarRepository calendarRepository;
	private final CalendarMembershipRepository membershipRepository;
	private final EventRepository eventRepository;
	private final EventLinkRepository eventLinkRepository;
	private final EventTagRepository eventTagRepository;
	private final TagRepository tagRepository;
	private final TaskRepository taskRepository;

	public EventService(
			OrbitCalendarRepository calendarRepository,
			CalendarMembershipRepository membershipRepository,
			EventRepository eventRepository,
			EventLinkRepository eventLinkRepository,
			EventTagRepository eventTagRepository,
			TagRepository tagRepository,
			TaskRepository taskRepository) {
		this.calendarRepository = calendarRepository;
		this.membershipRepository = membershipRepository;
		this.eventRepository = eventRepository;
		this.eventLinkRepository = eventLinkRepository;
		this.eventTagRepository = eventTagRepository;
		this.tagRepository = tagRepository;
		this.taskRepository = taskRepository;
	}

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
		OrbitCalendar calendar = calendarRepository.save(new OrbitCalendar(user, "Personal", "Asia/Kolkata"));
		membershipRepository.save(new CalendarMembership(calendar.getId(), user.getId(), "OWNER"));
		return calendar;
	}
}
