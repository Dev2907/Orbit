package com.orbit.backend.repository;

import com.orbit.backend.entity.EventTag;
import com.orbit.backend.entity.EventTagId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventTagRepository extends JpaRepository<EventTag, EventTagId> {
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM EventTag tag WHERE tag.eventId = :eventId")
	void deleteAllByEventId(@Param("eventId") UUID eventId);
}
