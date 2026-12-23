package com.orbit.backend.controller;

import com.orbit.backend.dto.AgendaResponse;
import com.orbit.backend.service.AgendaService;
import com.orbit.backend.service.AuthorizationService;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/agenda")
public class AgendaController {
    private final AgendaService agendaService;
    private final AuthorizationService authorization;

    public AgendaController(AgendaService agendaService, AuthorizationService authorization) {
        this.agendaService = agendaService;
        this.authorization = authorization;
    }

    @GetMapping
    public AgendaResponse getDay(@RequestParam LocalDate date, @RequestParam(defaultValue = "0") int page) {
        if (page < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid agenda page");
        return agendaService.getDay(authorization.requireCurrentUser(), date, page);
    }
}
