package com.orbit.backend.repository;

import com.orbit.backend.entity.Task;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND (:status IS NULL OR t.status = :status) "
            + "AND (:query = '' OR LOWER(t.name) LIKE LOWER(CONCAT('%', :query, '%')) "
            + "OR EXISTS (SELECT e.id FROM Event e WHERE e.id = t.eventId AND e.archivedAt IS NULL "
            + "AND LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "OR EXISTS (SELECT tt.taskId FROM TaskTag tt, Tag tag WHERE tt.taskId = t.id "
            + "AND tt.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
    Page<Task> searchActive(@Param("ownerId") UUID ownerId, @Param("status") String status,
            @Param("query") String query, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND (:status IS NULL OR t.status = :status) "
            + "AND t.deadline >= :deadlineStart AND t.deadline < :deadlineEnd "
            + "AND (:query = '' OR LOWER(t.name) LIKE LOWER(CONCAT('%', :query, '%')) "
            + "OR EXISTS (SELECT e.id FROM Event e WHERE e.id = t.eventId AND e.archivedAt IS NULL "
            + "AND LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "OR EXISTS (SELECT tt.taskId FROM TaskTag tt, Tag tag WHERE tt.taskId = t.id "
            + "AND tt.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
    Page<Task> searchActiveByDeadline(@Param("ownerId") UUID ownerId, @Param("status") String status,
            @Param("query") String query, @Param("deadlineStart") Instant deadlineStart,
            @Param("deadlineEnd") Instant deadlineEnd, Pageable pageable);

    long countByCalendar_Owner_IdAndArchivedAtIsNull(UUID ownerId);
    long countByCalendar_Owner_IdAndArchivedAtIsNullAndStatus(UUID ownerId, String status);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND t.status = 'OPEN' AND (t.deadline IS NULL OR (t.deadline >= :rangeStart AND t.deadline < :rangeEnd))")
    long countOpenTodayOrUndated(@Param("ownerId") UUID ownerId, @Param("rangeStart") Instant rangeStart,
            @Param("rangeEnd") Instant rangeEnd);
	java.util.Optional<Task> findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(UUID id, UUID ownerId);
	java.util.Optional<Task> findByIdAndEventIdAndCreatedBy_IdAndArchivedAtIsNull(UUID id, UUID eventId, UUID userId);
	List<Task> findAllByEventIdAndCreatedBy_IdAndArchivedAtIsNullOrderByCreatedAtAsc(UUID eventId, UUID userId);
}
