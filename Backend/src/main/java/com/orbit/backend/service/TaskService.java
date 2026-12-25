package com.orbit.backend.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.orbit.backend.dto.TaskCreateRequest;
import com.orbit.backend.dto.TaskListResponse;
import com.orbit.backend.dto.TaskResponse;
import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Tag;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.TaskLink;
import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.User;
import com.orbit.backend.exception.EventUnavailableException;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskLinkRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.TaskTagRepository;

@Service
public class TaskService {
	private static final String DEFAULT_CALENDAR_NAME = "Personal";
	private final ZoneId applicationZone;

	private final OrbitCalendarRepository calendarRepository;
	private final CalendarMembershipRepository membershipRepository;
	private final TaskRepository taskRepository;
	private final TaskLinkRepository taskLinkRepository;
	private final TagRepository tagRepository;
	private final TaskTagRepository taskTagRepository;
	private final EventRepository eventRepository;
	private final ReminderJobService reminderJobService;

	public TaskService(
			OrbitCalendarRepository calendarRepository,
			CalendarMembershipRepository membershipRepository,
			TaskRepository taskRepository,
			TaskLinkRepository taskLinkRepository,
			TagRepository tagRepository,
			TaskTagRepository taskTagRepository,
			EventRepository eventRepository,
			ReminderJobService reminderJobService,
			@Value("${orbit.calendar.time-zone:Asia/Kolkata}") String configuredTimeZone) {
		this.calendarRepository = calendarRepository;
		this.membershipRepository = membershipRepository;
		this.taskRepository = taskRepository;
		this.taskLinkRepository = taskLinkRepository;
		this.tagRepository = tagRepository;
		this.taskTagRepository = taskTagRepository;
		this.eventRepository = eventRepository;
		this.reminderJobService = reminderJobService;
		this.applicationZone = ZoneId.of(configuredTimeZone);
	}

	/** Create a task in the user’s calendar. */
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
		reminderJobService.syncTask(task);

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

	/** Update a task owned by the user. */
	@Transactional
	public TaskResponse update(java.util.UUID taskId, TaskCreateRequest request, User user) {
		Task task = taskRepository.findByIdAndCalendar_Owner_Id(taskId, user.getId())
				.orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
		if (request.eventId() != null
				&& !java.util.Objects.equals(request.eventId(), task.getEventId())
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
		reminderJobService.syncTask(task);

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
		Task task = taskRepository.findByIdAndCalendar_Owner_Id(taskId, user.getId())
				.orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
		List<TaskLink> links = taskLinkRepository.findAllByTask_IdOrderByCreatedAtAsc(taskId);
		return toResponse(task, taskTagRepository.findTagNamesByTaskId(taskId), links);
	}

    /** Return a filtered, sorted page of the user’s tasks. */
    @Transactional(readOnly = true)
    public TaskListResponse list(User user, String query, String status, int page, int size, String sort,
            LocalDate deadlineFrom, LocalDate deadlineTo) {
        String selectedStatus = switch (status.toLowerCase(Locale.ROOT)) {
            case "all" -> null;
            case "open" -> "OPEN";
            case "completed" -> "COMPLETED";
            default -> throw new IllegalArgumentException("Invalid task status");
        };
        Sort ordering = switch (sort.toLowerCase(Locale.ROOT)) {
            case "deadline" -> Sort.by(Sort.Order.asc("deadline").nullsLast(), Sort.Order.desc("createdAt"));
            case "priority" -> Sort.by(Sort.Order.desc("priority"), Sort.Order.asc("deadline").nullsLast(),
                    Sort.Order.desc("createdAt"));
            default -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        };
        Instant deadlineStart = deadlineFrom == null ? null : deadlineFrom.atStartOfDay(applicationZone).toInstant();
        // Use the next day as an exclusive bound so the final date is included.
        Instant deadlineEnd = deadlineTo == null ? null : deadlineTo.plusDays(1).atStartOfDay(applicationZone).toInstant();
        PageRequest pageRequest = PageRequest.of(page, size, ordering);
        ArchivedSearch filter = ArchivedSearch.parse(query);
        boolean archived = filter.archived();
        String search = filter.query();
        Page<Task> result = deadlineFrom == null
                ? taskRepository.search(user.getId(), selectedStatus, search, archived, pageRequest)
                : taskRepository.searchByDeadline(user.getId(), selectedStatus, search, archived, deadlineStart, deadlineEnd,
                        pageRequest);
        List<TaskListResponse.TaskItem> items = listItems(result.getContent());
        TaskRepository.TaskCounts counts = taskRepository.countTasks(user.getId(), archived);
        return new TaskListResponse(items, result.getTotalElements(), counts.getAllCount(),
                counts.getOpenCount(), counts.getCompletedCount(), page, size);
    }

    /** Build list responses with tags and event names for the supplied tasks. */
    List<TaskListResponse.TaskItem> listItems(List<Task> tasks) {
        // Fetch related names in batches to avoid a query per task.
        List<UUID> ids = tasks.stream().map(Task::getId).toList();
        Map<UUID, List<String>> tags = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] row : taskTagRepository.findTagNamesByTaskIds(ids)) {
                tags.computeIfAbsent((UUID) row[0], ignored -> new ArrayList<>()).add((String) row[1]);
            }
        }
        List<UUID> eventIds = tasks.stream().map(Task::getEventId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<UUID, String> eventNames = new HashMap<>();
        if (!eventIds.isEmpty()) {
            eventRepository.findAllById(eventIds).forEach(event -> eventNames.put(event.getId(), event.getName()));
        }
        return tasks.stream()
                .map(task -> new TaskListResponse.TaskItem(task.getId(), task.getName(), task.getEventId(), eventNames.get(task.getEventId()),
                            task.getDeadline(), task.getPriority(), task.getStatus(), tags.getOrDefault(task.getId(), List.of()),
                            task.getArchivedAt() != null, task.getRemindBeforeMinutes()))
                .toList();
    }

    @Transactional
    public void archive(UUID taskId, User user) {
        Task task = taskRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(taskId, user.getId())
                .orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
        task.archive(java.time.Instant.now());
        reminderJobService.syncTask(task);
    }

    @Transactional
    public void restore(UUID taskId, User user) {
        Task task = taskRepository.findByIdAndCalendar_Owner_Id(taskId, user.getId())
                .orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
        if (task.getArchivedAt() == null) throw new com.orbit.backend.exception.TaskUnavailableException();
        task.restore();
        reminderJobService.syncTask(task);
    }

    @Transactional
    public void delete(UUID taskId, User user) {
        Task task = taskRepository.findByIdAndCalendar_Owner_Id(taskId, user.getId())
                .orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
        taskRepository.delete(task);
    }

    @Transactional
    public void setCompletion(UUID taskId, boolean completed, User user) {
        Task task = taskRepository.findByIdAndCalendar_Owner_Id(taskId, user.getId())
                .orElseThrow(com.orbit.backend.exception.TaskUnavailableException::new);
        task.update(task.getEventId(), task.getName(), task.getDescription(), task.getDeadline(),
                task.getRemindBeforeMinutes(), task.getPriority(), completed);
        reminderJobService.syncTask(task);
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
		OrbitCalendar calendar = calendarRepository.save(new OrbitCalendar(user, DEFAULT_CALENDAR_NAME, applicationZone.getId()));
		membershipRepository.save(new CalendarMembership(calendar.getId(), user.getId(), "OWNER"));
		return calendar;
	}
}
