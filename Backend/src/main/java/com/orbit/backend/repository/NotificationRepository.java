package com.orbit.backend.repository;

import java.util.List;
import java.util.UUID;

import com.orbit.backend.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO notifications (user_id, reminder_job_id, task_id, event_id, message)
            VALUES (:userId, :jobId, :taskId, :eventId, :message)
            ON CONFLICT (reminder_job_id) DO NOTHING
            """, nativeQuery = true)
    void insertReminder(@Param("userId") UUID userId, @Param("jobId") UUID jobId,
            @Param("taskId") UUID taskId, @Param("eventId") UUID eventId, @Param("message") String message);
    List<Notification> findByUserIdOrderByCreatedAtDescIdDesc(UUID userId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.id = :id AND n.userId = :userId")
    int deleteOwned(@Param("id") UUID id, @Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.userId = :userId")
    int deleteAllOwned(@Param("userId") UUID userId);
}
