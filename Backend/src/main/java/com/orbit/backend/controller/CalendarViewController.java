package com.orbit.backend.controller;

import com.orbit.backend.dto.CalendarViewResponse;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.CalendarViewService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/calendar")
public class CalendarViewController {
    private final CalendarViewService calendar;
    private final AuthorizationService authorization;

    public CalendarViewController(CalendarViewService calendar, AuthorizationService authorization) {
        this.calendar = calendar;
        this.authorization = authorization;
    }

    @GetMapping
    public CalendarViewResponse getRange(@RequestParam LocalDate start, @RequestParam int days) {
        if (days < 1 || days > 42) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Calendar range must be 1–42 days");
        }
        return calendar.getRange(authorization.requireCurrentUser(), start, days);
    }

    @GetMapping("/day-preview")
    public CalendarViewResponse.DayPreview dayPreview(@RequestParam LocalDate date,
            @RequestParam(required = false) UUID excludeTaskId) {
        return calendar.getDayPreview(authorization.requireCurrentUser(), date, excludeTaskId);
    }
}
