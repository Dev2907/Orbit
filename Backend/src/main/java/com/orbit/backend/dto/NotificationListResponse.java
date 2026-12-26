package com.orbit.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotificationListResponse(List<Item> items, long notificationCount) {
    public record Item(UUID id, UUID taskId, UUID eventId, String message, Instant createdAt) {}
}
