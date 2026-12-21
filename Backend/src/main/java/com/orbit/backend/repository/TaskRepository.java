package com.orbit.backend.repository;

import com.orbit.backend.entity.Task;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, UUID> {
	java.util.Optional<Task> findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(UUID id, UUID ownerId);
	java.util.Optional<Task> findByIdAndEventIdAndCreatedBy_IdAndArchivedAtIsNull(UUID id, UUID eventId, UUID userId);
	List<Task> findAllByEventIdAndCreatedBy_IdAndArchivedAtIsNullOrderByCreatedAtAsc(UUID eventId, UUID userId);
}
