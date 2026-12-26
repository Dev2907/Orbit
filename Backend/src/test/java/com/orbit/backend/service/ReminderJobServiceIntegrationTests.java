package com.orbit.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.EntityManager;

import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ReminderJobServiceIntegrationTests {
    @Autowired private UserRepository users;
    @Autowired private OrbitCalendarRepository calendars;
    @Autowired private TaskRepository tasks;
    @Autowired private EventRepository events;
    @Autowired private ReminderJobService reminders;
    @Autowired private TaskService taskService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    void taskChangesRescheduleAndCompletionCancels() {
        User user = user();
        OrbitCalendar calendar = calendar(user);
        Instant deadline = Instant.parse("2030-01-15T15:00:00Z");
        Task task = tasks.save(new Task(calendar, user, null, "Study", null, deadline, 30, 2, false));
        reminders.syncTask(task);
        reminders.syncTask(task);
        assertEquals(3, count("task_id", task.getId(), "PENDING"));
        assertEquals(deadline.minusSeconds(1800), jdbc.queryForObject(
                "SELECT MIN(scheduled_at) FROM reminder_jobs WHERE task_id = ? AND status = 'PENDING'",
                java.sql.Timestamp.class, task.getId()).toInstant());
        assertEquals(deadline, jdbc.queryForObject(
                "SELECT MAX(scheduled_at) FROM reminder_jobs WHERE task_id = ? AND status = 'PENDING'",
                java.sql.Timestamp.class, task.getId()).toInstant());

        task.update(null, "Study", null, deadline.plusSeconds(3600), 30, 2, false);
        reminders.syncTask(task);
        assertEquals(3, count("task_id", task.getId(), "CANCELLED"));
        assertEquals(3, count("task_id", task.getId(), "PENDING"));
        taskService.setCompletion(task.getId(), true, user);
        assertEquals(0, count("task_id", task.getId(), "PENDING"));
        assertEquals(6, count("task_id", task.getId(), "CANCELLED"));
    }

    @Test
    void fixedTaskReminderWorksWithoutCustomLeadAndDoesNotDuplicateTenMinutes() {
        User user = user();
        OrbitCalendar calendar = calendar(user);
        Instant deadline = Instant.parse("2030-01-15T15:00:00Z");
        Task task = tasks.save(new Task(calendar, user, null, "Study", null, deadline, null, 2, false));
        reminders.syncTask(task);
        assertEquals(2, count("task_id", task.getId(), "PENDING"));
        task.update(null, "Study", null, deadline, 10, 2, false);
        reminders.syncTask(task);
        assertEquals(2, count("task_id", task.getId(), "PENDING"));
        task.update(null, "Study", null, null, 10, 2, false);
        reminders.syncTask(task);
        assertEquals(0, count("task_id", task.getId(), "PENDING"));
    }

    @Test
    void doesNotCreateRemindersForLeadTimesAlreadyPassed() {
        User user = user();
        OrbitCalendar calendar = calendar(user);
        Instant deadline = Instant.now().plusSeconds(300);
        Task task = tasks.save(new Task(calendar, user, null, "Study", null, deadline, 30, 2, false));
        reminders.syncTask(task);
        assertEquals(1, count("task_id", task.getId(), "PENDING"));
        task.update(null, "Study", null, Instant.now().minusSeconds(60), 30, 2, false);
        reminders.syncTask(task);
        assertEquals(0, count("task_id", task.getId(), "PENDING"));
    }

    @Test
    void eventWithoutLeadHasNoJobAndArchivingCancelsClaim() {
        User user = user();
        OrbitCalendar calendar = calendar(user);
        Instant start = Instant.parse("2030-01-15T15:00:00Z");
        Event event = events.save(new Event(calendar, user, "Exam", null, start, start.plusSeconds(3600), null));
        reminders.syncEvent(event);
        assertEquals(0, count("event_id", event.getId(), "PENDING"));
        event.update("Exam", null, start, start.plusSeconds(3600), 15);
        reminders.syncEvent(event);
        jdbc.update("""
                UPDATE reminder_jobs SET status = 'CLAIMED', lease_token = gen_random_uuid(),
                    lease_expires_at = CURRENT_TIMESTAMP + INTERVAL '60 seconds' WHERE event_id = ?
                """, event.getId());
        event.archive(Instant.now());
        reminders.syncEvent(event);
        assertEquals(1, count("event_id", event.getId(), "CANCELLED"));
        assertEquals(0, count("event_id", event.getId(), "CLAIMED"));
    }

    private int count(String column, UUID id, String status) {
        entityManager.flush();
        return jdbc.queryForObject("SELECT COUNT(*) FROM reminder_jobs WHERE " + column + " = ? AND status = ?",
                Integer.class, id, status);
    }

    private User user() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        return users.save(new User(suffix + "@example.com", suffix, "test-hash"));
    }

    private OrbitCalendar calendar(User user) {
        return calendars.save(new OrbitCalendar(user, "Personal", "UTC"));
    }
}
