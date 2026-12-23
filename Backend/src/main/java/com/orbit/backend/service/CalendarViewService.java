package com.orbit.backend.service;

import com.orbit.backend.dto.CalendarViewResponse;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.CalendarViewRepository;
import java.sql.Date;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CalendarViewService {
    private final CalendarViewRepository repository;
    private final ZoneId zone;

    public CalendarViewService(CalendarViewRepository repository,
            @Value("${orbit.calendar.time-zone:Asia/Kolkata}") String timeZone) {
        this.repository = repository;
        this.zone = ZoneId.of(timeZone);
    }

    @Transactional(readOnly = true)
    public CalendarViewResponse getRange(User user, LocalDate start, int days) {
        Map<LocalDate, CalendarViewResponse.Day> entries = loadDays(user.getId(), start, days);
        Instant now = Instant.now();
        LocalDate today = now.atZone(zone).toLocalDate();
        Instant dayStart = today.atStartOfDay(zone).toInstant();
        Instant dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant();
        Object[] counts = repository.countToday(user.getId(), dayStart, dayEnd, now, now.plus(Duration.ofHours(24)));
        var todayEntry = entries.get(today);
        if (todayEntry == null && (today.isBefore(start) || !today.isBefore(start.plusDays(days)))) {
            todayEntry = loadDays(user.getId(), today, 1).get(today);
        }
        List<CalendarViewResponse.Upcoming> upcoming = new ArrayList<>();
        for (Object value : repository.findUpcoming(user.getId(), now, now.plus(Duration.ofDays(7)), zone.getId())) {
            Object[] row = (Object[]) value;
            upcoming.add(new CalendarViewResponse.Upcoming((UUID) row[0], (String) row[1], (String) row[2],
                    localDate(row[3]), (String) row[4], (Boolean) row[5]));
        }
        var summary = new CalendarViewResponse.Summary(today, ((Number) counts[0]).longValue(),
                ((Number) counts[1]).longValue(), ((Number) counts[2]).longValue(),
                todayEntry == null ? List.of() : todayEntry.items(), upcoming);
        return new CalendarViewResponse(entries.values().stream().toList(), summary);
    }

    private Map<LocalDate, CalendarViewResponse.Day> loadDays(UUID ownerId, LocalDate start, int days) {
        var entries = new LinkedHashMap<LocalDate, CalendarViewResponse.Day>();
        for (Object value : repository.findDays(ownerId, start, days, zone.getId())) {
            Object[] row = (Object[]) value;
            LocalDate day = localDate(row[0]);
            var entry = entries.computeIfAbsent(day, key ->
                    new CalendarViewResponse.Day(key, ((Number) row[7]).longValue(), new ArrayList<>()));
            entry.items().add(new CalendarViewResponse.Item((UUID) row[1], (String) row[2], (String) row[3],
                    (String) row[4], (String) row[5], row[6] == null ? null : ((Number) row[6]).intValue()));
        }
        return entries;
    }

    private LocalDate localDate(Object value) {
        return value instanceof LocalDate date ? date : ((Date) value).toLocalDate();
    }
}
