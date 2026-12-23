package com.orbit.backend.service;

import com.orbit.backend.repository.EventRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventArchiveService {

	private final EventRepository eventRepository;
	private final long archiveAfterDays;

	public EventArchiveService(
			EventRepository eventRepository,
			@Value("${orbit.events.archive-after-days:30}") long archiveAfterDays) {
		if (archiveAfterDays < 1) {
			throw new IllegalArgumentException("Event archive retention must be at least one day.");
		}
		this.eventRepository = eventRepository;
		this.archiveAfterDays = archiveAfterDays;
	}

	/** Archive events that ended before the configured retention cutoff. */
	@Scheduled(cron = "${orbit.events.archive-cron:0 0 2 * * *}", zone = "UTC")
	@Transactional
	public int archiveEndedEvents() {
		Instant now = Instant.now();
		Instant cutoff = now.minus(archiveAfterDays, ChronoUnit.DAYS);
		return eventRepository.archiveEventsEndedBefore(cutoff, now);
	}
}
