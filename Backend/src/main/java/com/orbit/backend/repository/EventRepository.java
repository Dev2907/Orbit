package com.orbit.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.orbit.backend.entity.Event;

public interface EventRepository extends JpaRepository<Event, UUID> {
	java.util.Optional<Event> findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(UUID id, UUID ownerId);

	@Query(value = """
			SELECT * FROM events
			WHERE calendar_id = :calendarId
			  AND archived_at IS NULL
			  AND name ILIKE CONCAT('%', :query, '%')
			ORDER BY starts_at ASC
			LIMIT 10
			""", nativeQuery = true)
	List<Event> searchSelectableEvents(@Param("calendarId") UUID calendarId, @Param("query") String query);

	boolean existsByIdAndCalendar_IdAndArchivedAtIsNull(UUID id, UUID calendarId);

	@Modifying
	@Query("UPDATE Event e SET e.archivedAt = :archivedAt, e.updatedAt = :archivedAt "
			+ "WHERE e.archivedAt IS NULL AND e.endsAt < :cutoff")
	int archiveEventsEndedBefore(@Param("cutoff") Instant cutoff, @Param("archivedAt") Instant archivedAt);
}
