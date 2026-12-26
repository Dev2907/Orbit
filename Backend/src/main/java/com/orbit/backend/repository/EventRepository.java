package com.orbit.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.orbit.backend.entity.Event;

import jakarta.persistence.LockModeType;

public interface EventRepository extends JpaRepository<Event, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    java.util.Optional<Event> lockForReminder(@Param("id") UUID id);

    @Query("SELECT e FROM Event e WHERE e.calendar.owner.id = :ownerId AND e.archivedAt IS NULL "
            + "AND e.startsAt < :end AND e.endsAt >= :start ORDER BY e.startsAt ASC, e.id ASC")
    org.springframework.data.domain.Slice<Event> findAgendaEvents(@Param("ownerId") UUID ownerId,
            @Param("start") Instant start, @Param("end") Instant end, Pageable pageable);

	@Query("SELECT e FROM Event e WHERE e.calendar.owner.id = :ownerId "
			+ "AND ((:archived = true AND e.archivedAt IS NOT NULL) OR (:archived = false AND e.archivedAt IS NULL)) "
			+ "AND ((:status = 'upcoming' AND e.endsAt >= :now) OR (:status = 'past' AND e.endsAt < :now) OR :status = 'all') "
			+ "AND (:query = '' OR LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%')) "
			+ "OR EXISTS (SELECT et.eventId FROM EventTag et, Tag tag WHERE et.eventId = e.id "
			+ "AND et.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
	Page<Event> searchByStatus(@Param("ownerId") UUID ownerId, @Param("query") String query,
			@Param("status") String status, @Param("archived") boolean archived, @Param("now") Instant now, Pageable pageable);

	@Query("SELECT e FROM Event e WHERE e.calendar.owner.id = :ownerId "
			+ "AND ((:archived = true AND e.archivedAt IS NOT NULL) OR (:archived = false AND e.archivedAt IS NULL)) "
			+ "AND e.startsAt < :rangeEnd AND e.endsAt >= :rangeStart "
			+ "AND ((:status = 'upcoming' AND e.endsAt >= :now) OR (:status = 'past' AND e.endsAt < :now) OR :status = 'all') "
			+ "AND (:query = '' OR LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%')) "
			+ "OR EXISTS (SELECT et.eventId FROM EventTag et, Tag tag WHERE et.eventId = e.id "
			+ "AND et.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
	Page<Event> searchByRange(@Param("ownerId") UUID ownerId, @Param("query") String query,
			@Param("status") String status, @Param("archived") boolean archived, @Param("now") Instant now,
			@Param("rangeStart") Instant rangeStart, @Param("rangeEnd") Instant rangeEnd, Pageable pageable);

	interface EventCounts {
		long getAllCount();
		long getUpcomingCount();
		long getPastCount();
	}

	@Query("SELECT COUNT(e) AS allCount, "
			+ "COALESCE(SUM(CASE WHEN e.endsAt >= :now THEN 1 ELSE 0 END), 0) AS upcomingCount, "
			+ "COALESCE(SUM(CASE WHEN e.endsAt < :now THEN 1 ELSE 0 END), 0) AS pastCount "
			+ "FROM Event e WHERE e.calendar.owner.id = :ownerId "
			+ "AND ((:archived = true AND e.archivedAt IS NOT NULL) OR (:archived = false AND e.archivedAt IS NULL))")
	EventCounts countEvents(@Param("ownerId") UUID ownerId, @Param("now") Instant now, @Param("archived") boolean archived);

	@Query("SELECT COUNT(e) FROM Event e WHERE e.calendar.owner.id = :ownerId AND e.archivedAt IS NULL AND e.endsAt >= :now")
	long countUpcoming(@Param("ownerId") UUID ownerId, @Param("now") Instant now);

	@Query("SELECT COUNT(e) FROM Event e WHERE e.calendar.owner.id = :ownerId AND e.archivedAt IS NULL "
			+ "AND e.startsAt < :rangeEnd AND e.endsAt >= :rangeStart")
	long countOnDate(@Param("ownerId") UUID ownerId, @Param("rangeStart") Instant rangeStart,
			@Param("rangeEnd") Instant rangeEnd);
	java.util.Optional<Event> findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(UUID id, UUID ownerId);
	java.util.Optional<Event> findByIdAndCalendar_Owner_Id(UUID id, UUID ownerId);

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
