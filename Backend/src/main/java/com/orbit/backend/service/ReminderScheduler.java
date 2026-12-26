package com.orbit.backend.service;

import java.time.Instant;

import com.orbit.backend.repository.ReminderJobRepository;
import com.orbit.backend.entity.ReminderJob.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Polls for due reminders. Each job is processed in its own transaction. */
@Service
@ConditionalOnProperty(name = "orbit.notifications.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class ReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);
    private final ReminderJobRepository jobs;
    private final ReminderProcessor processor;

    public ReminderScheduler(ReminderJobRepository jobs, ReminderProcessor processor) {
        this.jobs = jobs;
        this.processor = processor;
    }

    @Scheduled(fixedDelayString = "${orbit.notifications.poll-delay-ms:5000}")
    public void processDueReminders() {
        for (var job : jobs.findDue(Instant.now(), Status.PENDING, Status.CLAIMED, PageRequest.of(0, 100))) {
            try {
                processor.process(job);
            } catch (RuntimeException error) {
                log.error("Could not process reminder {}", job.getId(), error);
            }
        }
    }
}
