package com.orbit.backend.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.orbit.backend.entity.ReminderJob;
import com.orbit.backend.entity.ReminderJob.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReminderJobRepository extends JpaRepository<ReminderJob, UUID> {
    @Query("SELECT j FROM ReminderJob j WHERE j.scheduledAt <= :now AND "
            + "(j.status = :pending OR (j.status = :claimed AND j.leaseExpiresAt <= :now)) "
            + "ORDER BY j.scheduledAt, j.id")
    List<ReminderJob> findDue(@Param("now") Instant now, @Param("pending") Status pending,
            @Param("claimed") Status claimed, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM ReminderJob j WHERE j.id = :id")
    Optional<ReminderJob> lockJob(@Param("id") UUID id);
    List<ReminderJob> findByTaskIdAndStatusIn(UUID taskId, Collection<Status> statuses);
    Optional<ReminderJob> findByEventIdAndStatusIn(UUID eventId, Collection<Status> statuses);
    boolean existsByTaskIdAndScheduledAtAndStatus(UUID taskId, Instant scheduledAt, Status status);
    boolean existsByEventIdAndScheduledAtAndStatus(UUID eventId, Instant scheduledAt, Status status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE ReminderJob j SET j.status = :cancelled, j.leaseToken = null, j.leaseExpiresAt = null, "
            + "j.updatedAt = :now WHERE j.status IN :active AND j.eventId IN "
            + "(SELECT e.id FROM Event e WHERE e.archivedAt IS NOT NULL)")
    int cancelArchivedEvents(@Param("active") Collection<Status> active,
            @Param("cancelled") Status cancelled, @Param("now") Instant now);
}
