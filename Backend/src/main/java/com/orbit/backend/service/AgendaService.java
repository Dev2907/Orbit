package com.orbit.backend.service;

import com.orbit.backend.dto.AgendaResponse;
import com.orbit.backend.dto.EventListResponse;
import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.EventTagRepository;
import com.orbit.backend.repository.TaskRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgendaService {
    private static final int PAGE_SIZE = 20;
    private final TaskRepository tasks;
    private final EventRepository events;
    private final EventTagRepository eventTags;
    private final TaskService taskService;
    private final ZoneId zone;

    public AgendaService(TaskRepository tasks, EventRepository events, EventTagRepository eventTags,
            TaskService taskService, @Value("${orbit.calendar.time-zone:Asia/Kolkata}") String timeZone) {
        this.tasks = tasks;
        this.events = events;
        this.eventTags = eventTags;
        this.taskService = taskService;
        this.zone = ZoneId.of(timeZone);
    }

    /** Load a day's tasks, overlapping events, linked tasks and summary in one response. */
    @Transactional(readOnly = true)
    public AgendaResponse getDay(User user, LocalDate date, int page) {
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
        PageRequest paging = PageRequest.of(page, PAGE_SIZE);
        var dayTasks = tasks.findAgendaTasks(user.getId(), start, end, paging);
        var dayEvents = events.findAgendaEvents(user.getId(), start, end, paging);
        var counts = tasks.countAgendaTasks(user.getId(), start, end);
        long eventTotal = events.countOnDate(user.getId(), start, end);

        List<UUID> eventIds = dayEvents.getContent().stream().map(Event::getId).toList();
        List<Task> related = eventIds.isEmpty() ? List.of() : tasks.findAgendaEventTasks(user.getId(), eventIds);
        Map<UUID, List<String>> tags = new HashMap<>();
        if (!eventIds.isEmpty()) {
            for (Object[] row : eventTags.findTagNamesByEventIds(eventIds)) {
                tags.computeIfAbsent((UUID) row[0], ignored -> new ArrayList<>()).add((String) row[1]);
            }
        }
        var eventItems = dayEvents.getContent().stream()
                .map(event -> new EventListResponse.EventItem(event.getId(), event.getName(), event.getStartsAt(),
                        event.getEndsAt(), tags.getOrDefault(event.getId(), List.of()),
                        false, event.getRemindBeforeMinutes()))
                .toList();
        return new AgendaResponse(taskService.listItems(dayTasks.getContent()), eventItems,
                taskService.listItems(related), counts.getAllCount(), counts.getCompletedCount(), eventTotal,
                dayTasks.hasNext() || dayEvents.hasNext());
    }
}
