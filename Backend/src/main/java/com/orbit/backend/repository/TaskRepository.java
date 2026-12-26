package com.orbit.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.orbit.backend.entity.Task;

import jakarta.persistence.LockModeType;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.id = :id")
    java.util.Optional<Task> lockForReminder(@Param("id") UUID id);

    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND t.deadline >= :start AND t.deadline < :end ORDER BY t.deadline ASC, t.id ASC")
    org.springframework.data.domain.Slice<Task> findAgendaTasks(@Param("ownerId") UUID ownerId,
            @Param("start") Instant start, @Param("end") Instant end, Pageable pageable);

    interface AgendaTaskCounts {
        long getAllCount();
        long getCompletedCount();
    }

    @Query("SELECT COUNT(t) AS allCount, "
            + "COALESCE(SUM(CASE WHEN t.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedCount "
            + "FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND t.deadline >= :start AND t.deadline < :end")
    AgendaTaskCounts countAgendaTasks(@Param("ownerId") UUID ownerId,
            @Param("start") Instant start, @Param("end") Instant end);

    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND t.eventId IN :eventIds ORDER BY t.createdAt ASC, t.id ASC")
    List<Task> findAgendaEventTasks(@Param("ownerId") UUID ownerId, @Param("eventIds") List<UUID> eventIds);

    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId "
            + "AND ((:archived = true AND t.archivedAt IS NOT NULL) OR (:archived = false AND t.archivedAt IS NULL)) "
            + "AND (:status IS NULL OR t.status = :status) "
            + "AND (:query = '' OR LOWER(t.name) LIKE LOWER(CONCAT('%', :query, '%')) "
            + "OR EXISTS (SELECT e.id FROM Event e WHERE e.id = t.eventId AND (e.archivedAt IS NULL OR :archived = true) "
            + "AND LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "OR EXISTS (SELECT tt.taskId FROM TaskTag tt, Tag tag WHERE tt.taskId = t.id "
            + "AND tt.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
    Page<Task> search(@Param("ownerId") UUID ownerId, @Param("status") String status,
            @Param("query") String query, @Param("archived") boolean archived, Pageable pageable);

    @Query("SELECT t FROM Task t WHERE t.calendar.owner.id = :ownerId "
            + "AND ((:archived = true AND t.archivedAt IS NOT NULL) OR (:archived = false AND t.archivedAt IS NULL)) "
            + "AND (:status IS NULL OR t.status = :status) "
            + "AND t.deadline >= :deadlineStart AND t.deadline < :deadlineEnd "
            + "AND (:query = '' OR LOWER(t.name) LIKE LOWER(CONCAT('%', :query, '%')) "
            + "OR EXISTS (SELECT e.id FROM Event e WHERE e.id = t.eventId AND (e.archivedAt IS NULL OR :archived = true) "
            + "AND LOWER(e.name) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "OR EXISTS (SELECT tt.taskId FROM TaskTag tt, Tag tag WHERE tt.taskId = t.id "
            + "AND tt.tagId = tag.id AND LOWER(tag.name) LIKE LOWER(CONCAT('%', :query, '%'))))")
    Page<Task> searchByDeadline(@Param("ownerId") UUID ownerId, @Param("status") String status,
            @Param("query") String query, @Param("archived") boolean archived, @Param("deadlineStart") Instant deadlineStart,
            @Param("deadlineEnd") Instant deadlineEnd, Pageable pageable);

    long countByCalendar_Owner_IdAndArchivedAtIsNullAndStatus(UUID ownerId, String status);

    interface TaskCounts {
        long getAllCount();
        long getOpenCount();
        long getCompletedCount();
    }

    @Query("SELECT COUNT(t) AS allCount, "
            + "COALESCE(SUM(CASE WHEN t.status = 'OPEN' THEN 1 ELSE 0 END), 0) AS openCount, "
            + "COALESCE(SUM(CASE WHEN t.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedCount "
            + "FROM Task t WHERE t.calendar.owner.id = :ownerId "
            + "AND ((:archived = true AND t.archivedAt IS NOT NULL) OR (:archived = false AND t.archivedAt IS NULL))")
    TaskCounts countTasks(@Param("ownerId") UUID ownerId, @Param("archived") boolean archived);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.calendar.owner.id = :ownerId AND t.archivedAt IS NULL "
            + "AND t.status = 'OPEN' AND (t.deadline IS NULL OR (t.deadline >= :rangeStart AND t.deadline < :rangeEnd))")
    long countOpenTodayOrUndated(@Param("ownerId") UUID ownerId, @Param("rangeStart") Instant rangeStart,
            @Param("rangeEnd") Instant rangeEnd);
	java.util.Optional<Task> findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(UUID id, UUID ownerId);
	java.util.Optional<Task> findByIdAndCalendar_Owner_Id(UUID id, UUID ownerId);
	java.util.Optional<Task> findByIdAndEventIdAndCreatedBy_IdAndArchivedAtIsNull(UUID id, UUID eventId, UUID userId);
	List<Task> findAllByEventIdAndCreatedBy_IdAndArchivedAtIsNullOrderByCreatedAtAsc(UUID eventId, UUID userId);
}
