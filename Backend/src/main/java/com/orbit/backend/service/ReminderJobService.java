package com.orbit.backend.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.ReminderJob;
import com.orbit.backend.entity.ReminderJob.Status;
import com.orbit.backend.entity.Task;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.ReminderJobRepository;
import com.orbit.backend.repository.TaskRepository;

/** Keeps reminder jobs in sync within the task or event transaction. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ReminderJobService {
    private static final List<Status> ACTIVE = List.of(Status.PENDING, Status.CLAIMED);

    private final ReminderJobRepository jobs;
    private final TaskRepository tasks;
    private final EventRepository events;

    public ReminderJobService(ReminderJobRepository jobs, TaskRepository tasks, EventRepository events) {
        this.jobs = jobs;
        this.tasks = tasks;
        this.events = events;
    }

    public void syncTask(Task task) {
        // Serialize changes for this source before checking for an existing job.
        tasks.lockForReminder(task.getId());
        Instant scheduledAt = null;
        if (task.getArchivedAt() == null && task.getDeadline() != null && task.getRemindBeforeMinutes() != null
                && ("OPEN".equals(task.getStatus()) || "IN_PROGRESS".equals(task.getStatus()))) {
            scheduledAt = task.getDeadline().minusSeconds(task.getRemindBeforeMinutes() * 60L);
        }
        sync(task.getCalendar().getOwner().getId(), task.getId(), null, scheduledAt,
                jobs.findByTaskIdAndStatusIn(task.getId(), ACTIVE));
    }

    public void syncEvent(Event event) {
        events.lockForReminder(event.getId());
        Instant scheduledAt = null;
        if (event.getArchivedAt() == null && event.getRemindBeforeMinutes() != null) {
            scheduledAt = event.getStartsAt().minusSeconds(event.getRemindBeforeMinutes() * 60L);
        }
        sync(event.getCalendar().getOwner().getId(), null, event.getId(), scheduledAt,
                jobs.findByEventIdAndStatusIn(event.getId(), ACTIVE));
    }

    /**
     * Reconcile one source's reminder with its current settings.
     *
     * The caller supplies the active job (PENDING or CLAIMED). This can still be
     * cancelled or replaced. A COMPLETED job is historical and is excluded from
     * that lookup, so we check for it separately before creating a new job.
     *
     * - Same active time — keep the job and any current claim.
     * - Changed or removed reminder — cancel the active job.
     * - No desired time — stop without creating a job.
     * - Desired time already completed — do not send it again.
     * - Otherwise — create a new pending job for the desired time.
     * 
     */
    private void sync(UUID userId, UUID taskId, UUID eventId, Instant scheduledAt, Optional<ReminderJob> active) {
        if (active.isPresent()) {
            ReminderJob job = active.get();
            // PostgreSQL stores timestamps at microsecond precision.
            if (scheduledAt != null && Duration.between(job.getScheduledAt(), scheduledAt).abs().toNanos() < 1_000) {
                return;
            }
            job.cancel();
            jobs.flush(); // Cancel before inserting to satisfy the unique active-job index.
        }
        if (scheduledAt == null) return;

        // Active jobs were checked above. Look for a completed occurrence at
        // this exact time so editing a name cannot trigger another notification.
        boolean completed = taskId != null
                ? jobs.existsByTaskIdAndScheduledAtAndStatus(taskId, scheduledAt, Status.COMPLETED)
                : jobs.existsByEventIdAndScheduledAtAndStatus(eventId, scheduledAt, Status.COMPLETED);
        if (!completed) jobs.save(new ReminderJob(userId, taskId, eventId, scheduledAt));
    }

    public void cancelArchivedEvents() {
        jobs.cancelArchivedEvents(ACTIVE, Status.CANCELLED, Instant.now());
    }
}
