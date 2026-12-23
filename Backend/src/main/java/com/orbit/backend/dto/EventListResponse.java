package com.orbit.backend.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventListResponse(List<EventItem> events, long total, long allCount, long upcomingCount,
        long pastCount, int page, int size) {
    public record EventItem(UUID id, String name, Instant startsAt, Instant endsAt, List<String> tags, boolean archived, Integer remindBeforeMinutes) {}
}
