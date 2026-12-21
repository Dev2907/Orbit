package com.orbit.backend.service;

import com.orbit.backend.dto.TaskCreateRequest;
import com.orbit.backend.dto.TaskResponse;
import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Tag;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.TaskLink;
import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.User;
import com.orbit.backend.entity.Event;
import com.orbit.backend.exception.EventUnavailableException;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskLinkRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.TaskTagRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

	private static final String DEFAULT_CALENDAR_NAME = "Personal";
	private static final String DEFAULT_TIME_ZONE = "Asia/Kolkata";

	private final OrbitCalendarRepository calendarRepository;
	private final CalendarMembershipRepository membershipRepository;
	private final TaskRepository taskRepository;
	private final TaskLinkRepository taskLinkRepository;
	private final TagRepository tagRepository;
	private final TaskTagRepository taskTagRepository;
	private final EventRepository eventRepository;

	public TaskService(
			OrbitCalendarRepository calendarRepository,
			CalendarMembershipRepository membershipRepository,
			TaskRepository taskRepository,
			TaskLinkRepository taskLinkRepository,
			TagRepository tagRepository,
			TaskTagRepository taskTagRepository,
			EventRepository eventRepository) {
		this.calendarRepository = calendarRepository;
		this.membershipRepository = membershipRepository;
		this.taskRepository = taskRepository;
		this.taskLinkRepository = taskLinkRepository;
		this.tagRepository = tagRepository;
		this.taskTagRepository = taskTagRepository;
		this.eventRepository = eventRepository;
	}

	@Transactional
	public TaskResponse create(TaskCreateRequest request, User user) {
		OrbitCalendar calendar = calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId())
				.orElseGet(() -> createPersonalCalendar(user));
		if (request.eventId() != null
				&& !eventRepository.existsByIdAndCalendar_IdAndArchivedAtIsNull(request.eventId(), calendar.getId())) {
			throw new EventUnavailableException();
		}

		Task task = taskRepository.save(new Task(
				calendar,
				user,
				request.eventId(),
				request.name(),
				request.description() == null || request.description().isBlank() ? null : request.description(),
				request.deadline(),
				request.remindBeforeMinutes(),
				request.priority(),
				request.completed()));

		List<TaskLink> links = request.links().stream()
				.map(link -> new TaskLink(task, link.label(), link.url()))
				.toList();
		List<TaskLink> savedLinks = taskLinkRepository.saveAll(links);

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
			taskTagRepository.save(new TaskTag(task.getId(), tag.getId(), calendar.getId()));
		}

		List<TaskResponse.TaskLinkResponse> linkResponses = savedLinks.stream()
				.map(link -> new TaskResponse.TaskLinkResponse(link.getId(), link.getLabel(), link.getUrl()))
				.toList();
		List<String> tagNames = calendarTagsByName.values().stream().map(Tag::getName).toList();

		return new TaskResponse(
				task.getId(),
				calendar.getId(),
				task.getEventId(),
				request.eventId() == null ? null : eventRepository.findById(request.eventId()).map(Event::getName).orElse(null),
				task.getName(),
				task.getDescription(),
				task.getDeadline(),
				task.getRemindBeforeMinutes(),
				task.getPriority(),
				task.getStatus(),
				tagNames,
				linkResponses,
				task.getCreatedAt(),
				task.getUpdatedAt());
	}

	@Transactional
	public TaskResponse update(java.util.UUID taskId, TaskCreateRequest request, User user) {
		Task task = taskRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(taskId, user.getId())
				.orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
		if (request.eventId() != null
				&& !eventRepository.existsByIdAndCalendar_IdAndArchivedAtIsNull(request.eventId(), task.getCalendar().getId())) {
			throw new EventUnavailableException();
		}

		task.update(
				request.eventId(),
				request.name(),
				request.description() == null || request.description().isBlank() ? null : request.description(),
				request.deadline(),
				request.remindBeforeMinutes(),
				request.priority(),
				request.completed());
		taskRepository.saveAndFlush(task);

		taskLinkRepository.deleteAllByTask_Id(taskId);
		List<TaskLink> savedLinks = taskLinkRepository.saveAll(request.links().stream()
				.map(link -> new TaskLink(task, link.label(), link.url()))
				.toList());

		taskTagRepository.deleteAllByTaskId(taskId);
		Map<String, Tag> calendarTagsByName = new LinkedHashMap<>();
		for (String requestedTag : request.tags()) {
			String normalizedName = requestedTag.trim();
			String lookupKey = normalizedName.toLowerCase(Locale.ROOT);
			Tag tag = calendarTagsByName.get(lookupKey);
			if (tag == null) {
				tag = tagRepository.findByCalendar_IdAndNameIgnoreCase(task.getCalendar().getId(), normalizedName)
						.orElseGet(() -> tagRepository.save(new Tag(task.getCalendar(), normalizedName)));
				calendarTagsByName.put(lookupKey, tag);
			}
			taskTagRepository.save(new TaskTag(taskId, tag.getId(), task.getCalendar().getId()));
		}
		return new TaskResponse(
				task.getId(), task.getCalendar().getId(), task.getEventId(),
				request.eventId() == null ? null : eventRepository.findById(request.eventId()).map(Event::getName).orElse(null),
				task.getName(), task.getDescription(),
				task.getDeadline(), task.getRemindBeforeMinutes(), task.getPriority(), task.getStatus(),
				calendarTagsByName.values().stream().map(Tag::getName).toList(),
				savedLinks.stream().map(link -> new TaskResponse.TaskLinkResponse(link.getId(), link.getLabel(), link.getUrl())).toList(),
				task.getCreatedAt(), task.getUpdatedAt());
	}

	@Transactional(readOnly = true)
	public TaskResponse get(java.util.UUID taskId, User user) {
		Task task = taskRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(taskId, user.getId())
				.orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
		List<TaskLink> links = taskLinkRepository.findAllByTask_IdOrderByCreatedAtAsc(taskId);
		return toResponse(task, taskTagRepository.findTagNamesByTaskId(taskId), links);
	}

	private TaskResponse toResponse(Task task, List<String> tagNames, List<TaskLink> links) {
		Event event = task.getEventId() == null ? null : eventRepository.findById(task.getEventId()).orElse(null);
		return new TaskResponse(
				task.getId(),
				task.getCalendar().getId(),
				task.getEventId(),
				event == null ? null : event.getName(),
				task.getName(),
				task.getDescription(),
				task.getDeadline(),
				task.getRemindBeforeMinutes(),
				task.getPriority(),
				task.getStatus(),
				tagNames,
				links.stream().map(link -> new TaskResponse.TaskLinkResponse(link.getId(), link.getLabel(), link.getUrl())).toList(),
				task.getCreatedAt(),
				task.getUpdatedAt());
	}

	@Transactional(readOnly = true)
	public List<String> getTags(User user) {
		return calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId())
				.map(calendar -> tagRepository.findAllByCalendar_IdOrderByNameAsc(calendar.getId()).stream()
						.map(Tag::getName)
						.toList())
				.orElseGet(List::of);
	}

	private OrbitCalendar createPersonalCalendar(User user) {
		OrbitCalendar calendar = calendarRepository.save(new OrbitCalendar(user, DEFAULT_CALENDAR_NAME, DEFAULT_TIME_ZONE));
		membershipRepository.save(new CalendarMembership(calendar.getId(), user.getId(), "OWNER"));
		return calendar;
	}
}
