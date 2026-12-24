package com.orbit.backend.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CalendarViewResponse(List<Day> days, List<Span> spans, Summary summary) {
    public record DayPreview(LocalDate date, long total, List<PreviewItem> items) {}

    public record PreviewItem(UUID id, String name, String type, String time) {}
    public record Span(UUID id, String name, LocalDate start, LocalDate end) {}
    public record Day(LocalDate date, long total, List<Item> items) {}

    public record Item(UUID id, String name, String type, String time, String status, Integer priority) {}

    public record Upcoming(UUID id, String name, String type, LocalDate date, String time, boolean ongoing) {}

    public record Summary(LocalDate date, long tasks, long events, long dueSoon,
            List<Item> todayItems, List<Upcoming> upcoming) {}
}
