package com.orbit.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.ReminderJobRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "orbit.notifications.scheduler-enabled=false")
@Transactional
class ReminderProcessorIntegrationTests {
    @Autowired private UserRepository users;
    @Autowired private OrbitCalendarRepository calendars;
    @Autowired private TaskRepository tasks;
    @Autowired private EventRepository events;
    @Autowired private ReminderJobRepository jobs;
    @Autowired private ReminderProcessor processor;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    void schedulerDeliversDueTaskAndEventOnce() {
        User user = user();
        OrbitCalendar calendar = calendars.save(new OrbitCalendar(user, "Personal", "UTC"));
        Instant due = Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.MICROS);
        Task task = tasks.save(new Task(calendar, user, null, "Study", null, due, null, 2, false));
        Event event = events.save(new Event(calendar, user, "Exam", null, due.plusSeconds(600),
                due.plusSeconds(4200), 10));
        entityManager.flush();
        UUID taskJob = job(user, task.getId(), null, due);
        UUID eventJob = job(user, null, event.getId(), due);
        new ReminderScheduler(jobs, processor).processDueReminders();
        processor.process(jobs.findById(taskJob).orElseThrow());
        entityManager.flush();
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ?", Integer.class, user.getId()));
        assertEquals(2, jdbc.queryForObject(
                "SELECT count(*) FROM reminder_jobs WHERE user_id = ? AND status = 'COMPLETED'", Integer.class, user.getId()));
    }

    @Test
    void skipsLiveClaimsAndCancelsInvalidSources() {
        User user = user();
        OrbitCalendar calendar = calendars.save(new OrbitCalendar(user, "Personal", "UTC"));
        Instant due = Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.MICROS);
        Task task = tasks.save(new Task(calendar, user, null, "Study", null, due.plusSeconds(120), null, 2, false));
        entityManager.flush();
        UUID id = job(user, task.getId(), null, due);
        jdbc.update("UPDATE reminder_jobs SET status = 'CLAIMED', lease_token = gen_random_uuid(), "
                + "lease_expires_at = CURRENT_TIMESTAMP + INTERVAL '1 minute' WHERE id = ?", id);
        new ReminderScheduler(jobs, processor).processDueReminders();
        assertEquals("CLAIMED", jdbc.queryForObject("SELECT status FROM reminder_jobs WHERE id = ?", String.class, id));
        jdbc.update("UPDATE reminder_jobs SET lease_expires_at = CURRENT_TIMESTAMP - INTERVAL '1 minute' WHERE id = ?", id);
        new ReminderScheduler(jobs, processor).processDueReminders();
        entityManager.flush();
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM reminder_jobs WHERE id = ?", String.class, id));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM notifications WHERE user_id = ?", Integer.class, user.getId()));
    }

    private UUID job(User user, UUID task, UUID event, Instant due) {
        return jdbc.queryForObject("""
                INSERT INTO reminder_jobs (user_id, task_id, event_id, scheduled_at)
                VALUES (?, ?, ?, ?) RETURNING id
                """, UUID.class, user.getId(), task, event, java.sql.Timestamp.from(due));
    }

    private User user() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return users.save(new User(suffix + "@example.com", suffix, "test-hash"));
    }
}
