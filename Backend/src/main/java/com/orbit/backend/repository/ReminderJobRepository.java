package com.orbit.backend.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.orbit.backend.entity.ReminderJob;
import com.orbit.backend.entity.ReminderJob.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReminderJobRepository extends JpaRepository<ReminderJob, UUID> {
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
