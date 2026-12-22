package com.orbit.backend.repository;

import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.TaskTagId;
import java.util.UUID;
import java.util.List;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskTagRepository extends JpaRepository<TaskTag, TaskTagId> {
	long countByTaskId(UUID taskId);

	@Query(value = "SELECT tags.name FROM tags JOIN task_tags ON task_tags.tag_id = tags.id "
			+ "WHERE task_tags.task_id = :taskId ORDER BY tags.name ASC", nativeQuery = true)
	List<String> findTagNamesByTaskId(@Param("taskId") UUID taskId);

    @Query(value = "SELECT task_tags.task_id, tags.name FROM task_tags JOIN tags ON tags.id = task_tags.tag_id "
            + "WHERE task_tags.task_id IN (:taskIds)", nativeQuery = true)
    List<Object[]> findTagNamesByTaskIds(@Param("taskIds") Collection<UUID> taskIds);
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM TaskTag tag WHERE tag.taskId = :taskId")
	void deleteAllByTaskId(@Param("taskId") UUID taskId);
}
