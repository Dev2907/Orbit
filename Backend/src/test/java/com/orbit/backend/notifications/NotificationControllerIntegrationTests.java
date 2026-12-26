package com.orbit.backend.notifications;

import java.time.Instant;
import java.util.UUID;

import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.UserRepository;
import com.orbit.backend.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationControllerIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private OrbitCalendarRepository calendars;
    @Autowired private TaskRepository tasks;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private NotificationService notifications;

    @Test
    void notificationsArePrivateAndDeletedWhenOpened() throws Exception {
        User owner = user();
        User other = user();
        UUID notification = notification(owner);
        notification(other);
        String ownerToken = login(owner);
        String otherToken = login(other);

        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications").header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationCount").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(notification.toString()));
        mvc.perform(delete("/api/notifications/{id}", notification).header("Authorization", otherToken))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/notifications/{id}", notification).header("Authorization", ownerToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notificationCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(delete("/api/notifications").header("Authorization", otherToken))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications").header("Authorization", otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notificationCount").value(0));
    }

    @Test
    void listReturnsAllNotifications() {
        User owner = user();
        notification(owner);
        notification(owner);
        var result = notifications.list(owner.getId());
        assertEquals(2, result.items().size());
        assertEquals(2, result.notificationCount());
    }

    private User user() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return users.saveAndFlush(new User(suffix + "@example.com", "User_" + suffix,
                passwords.encode("test-password-123")));
    }

    private UUID notification(User user) {
        OrbitCalendar calendar = calendars.saveAndFlush(new OrbitCalendar(user, "Personal", "UTC"));
        Task task = tasks.saveAndFlush(new Task(calendar, user, null, "Study", null, Instant.now(), 0, 2, false));
        UUID job = jdbc.queryForObject("""
                INSERT INTO reminder_jobs (user_id, task_id, scheduled_at, status)
                VALUES (?, ?, CURRENT_TIMESTAMP, 'COMPLETED') RETURNING id
                """, UUID.class, user.getId(), task.getId());
        return jdbc.queryForObject("""
                INSERT INTO notifications (user_id, reminder_job_id, task_id, message)
                VALUES (?, ?, ?, 'Task reminder: Study') RETURNING id
                """, UUID.class, user.getId(), job, task.getId());
    }

    private String login(User user) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"%s","password":"test-password-123"}
                                """.formatted(user.getEmail())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + body.replaceFirst(".*?\\\"accessToken\\\":\\\"([^\\\"]+)\\\".*", "$1");
    }
}
