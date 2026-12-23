package com.orbit.backend.service;

import com.orbit.backend.dto.SidebarCountsResponse;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.TaskRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScheduleCountService {
    private final TaskRepository taskRepository;
    private final EventRepository eventRepository;

    public ScheduleCountService(TaskRepository taskRepository, EventRepository eventRepository) {
        this.taskRepository = taskRepository;
        this.eventRepository = eventRepository;
    }

    /** Calculate the task and event counts shown in the sidebar. */
    @Transactional(readOnly = true)
    public SidebarCountsResponse getCounts(User user) {
        return new SidebarCountsResponse(taskRepository.countByCalendar_Owner_IdAndArchivedAtIsNullAndStatus(user.getId(), "OPEN"),
                eventRepository.countUpcoming(user.getId(), Instant.now()));
    }
}
