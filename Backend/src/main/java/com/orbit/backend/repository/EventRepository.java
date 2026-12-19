package com.orbit.backend.repository;

import com.orbit.backend.entity.Event;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, UUID> {
	List<Event> findAllByCalendar_IdAndArchivedAtIsNullOrderByStartsAtAsc(UUID calendarId);

	boolean existsByIdAndCalendar_IdAndArchivedAtIsNull(UUID id, UUID calendarId);
}
