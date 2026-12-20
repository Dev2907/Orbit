package com.orbit.backend.repository;

import com.orbit.backend.entity.TaskLink;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskLinkRepository extends JpaRepository<TaskLink, UUID> {
	List<TaskLink> findAllByTask_IdOrderByCreatedAtAsc(UUID taskId);
	void deleteAllByTask_Id(UUID taskId);
}
