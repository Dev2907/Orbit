package com.orbit.backend.controller;

import java.util.UUID;

import com.orbit.backend.dto.NotificationListResponse;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;
    private final AuthorizationService authorization;

    public NotificationController(NotificationService notifications, AuthorizationService authorization) {
        this.notifications = notifications;
        this.authorization = authorization;
    }

    @GetMapping
    public NotificationListResponse list() {
        return notifications.list(authorization.requireCurrentUserId());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        notifications.delete(authorization.requireCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> clear() {
        notifications.clear(authorization.requireCurrentUserId());
        return ResponseEntity.noContent().build();
    }
}
