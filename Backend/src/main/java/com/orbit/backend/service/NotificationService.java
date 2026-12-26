package com.orbit.backend.service;

import java.util.UUID;

import com.orbit.backend.dto.NotificationListResponse;
import com.orbit.backend.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public NotificationListResponse list(UUID userId) {
        var items = notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(n -> new NotificationListResponse.Item(n.getId(), n.getTaskId(), n.getEventId(),
                        n.getMessage(), n.getCreatedAt()))
                .toList();
        return new NotificationListResponse(items, items.size());
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        if (notifications.deleteOwned(id, userId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found");
        }
    }

    @Transactional
    public void clear(UUID userId) {
        notifications.deleteAllOwned(userId);
    }
}
