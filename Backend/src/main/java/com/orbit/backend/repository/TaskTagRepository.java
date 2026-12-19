package com.orbit.backend.repository;

import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.TaskTagId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskTagRepository extends JpaRepository<TaskTag, TaskTagId> {
	long countByTaskId(UUID taskId);
}
