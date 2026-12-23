package com.orbit.backend.dto;

import java.util.List;

public record AgendaResponse(
        List<TaskListResponse.TaskItem> tasks,
        List<EventListResponse.EventItem> events,
        List<TaskListResponse.TaskItem> relatedTasks,
        long taskTotal,
        long completed,
        long eventTotal,
        boolean hasMore
) {}
