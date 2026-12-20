package com.orbit.backend.repository;

import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.TaskTagId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskTagRepository extends JpaRepository<TaskTag, TaskTagId> {
	long countByTaskId(UUID taskId);
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM TaskTag tag WHERE tag.taskId = :taskId")
	void deleteAllByTaskId(@Param("taskId") UUID taskId);
}
