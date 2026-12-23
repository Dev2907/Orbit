package com.orbit.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskListResponse(
        List<TaskItem> tasks,
        long total,
        long allCount,
        long openCount,
        long completedCount,
        int page,
        int size
) {
    public record TaskItem(UUID id, String name, UUID eventId, String eventName, Instant deadline, Integer priority, String status, List<String> tags, boolean archived, Integer remindBeforeMinutes) {
    }
}
