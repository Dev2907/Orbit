package com.orbit.backend.service;

import java.time.Instant;

import com.orbit.backend.entity.ReminderJob;
import com.orbit.backend.entity.ReminderJob.Status;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.NotificationRepository;
import com.orbit.backend.repository.ReminderJobRepository;
import com.orbit.backend.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Delivers one reminder and completes its job in the same transaction. */
@Service
public class ReminderProcessor {
    private final ReminderJobRepository jobs;
    private final TaskRepository tasks;
    private final EventRepository events;
    private final NotificationRepository notifications;

    public ReminderProcessor(ReminderJobRepository jobs, TaskRepository tasks,
            EventRepository events, NotificationRepository notifications) {
        this.jobs = jobs;
        this.tasks = tasks;
        this.events = events;
        this.notifications = notifications;
    }

    @Transactional
    public void process(ReminderJob candidate) {
        // Lock the source before the job, matching task/event updates and the C++ worker.
        String name;
        boolean valid;
        if (candidate.getTaskId() != null) {
            var task = tasks.lockForReminder(candidate.getTaskId());
            if (task.isEmpty()) return;
            var t = task.get();
            name = t.getName();
            Instant deadline = t.getDeadline();
            valid = t.getArchivedAt() == null && ("OPEN".equals(t.getStatus()) || "IN_PROGRESS".equals(t.getStatus()))
                    && t.getCalendar().getOwner().getId().equals(candidate.getUserId()) && deadline != null
                    && (candidate.getScheduledAt().equals(deadline)
                        || candidate.getScheduledAt().equals(deadline.minusSeconds(600))
                        || t.getRemindBeforeMinutes() != null && candidate.getScheduledAt()
                            .equals(deadline.minusSeconds(t.getRemindBeforeMinutes() * 60L)));
        } else {
            var event = events.lockForReminder(candidate.getEventId());
            if (event.isEmpty()) return;
            var e = event.get();
            name = e.getName();
            valid = e.getArchivedAt() == null && e.getRemindBeforeMinutes() != null
                    && e.getCalendar().getOwner().getId().equals(candidate.getUserId())
                    && candidate.getScheduledAt().equals(e.getStartsAt().minusSeconds(e.getRemindBeforeMinutes() * 60L));
        }

        var locked = jobs.lockJob(candidate.getId());
        if (locked.isEmpty()) return;
        var job = locked.get();
        Instant now = Instant.now();
        if (job.getScheduledAt().isAfter(now)) return;
        // A live C++ claim belongs to that worker. Expired claims can be recovered here.
        if (job.getStatus() != Status.PENDING && !(job.getStatus() == Status.CLAIMED
                && !job.getLeaseExpiresAt().isAfter(now))) return;
        if (!valid) {
            job.cancel();
            return;
        }
        String prefix = job.getTaskId() != null ? "Task reminder: " : "Event reminder: ";
        notifications.insertReminder(job.getUserId(), job.getId(), job.getTaskId(), job.getEventId(), prefix + name);
        job.complete();
    }
}
