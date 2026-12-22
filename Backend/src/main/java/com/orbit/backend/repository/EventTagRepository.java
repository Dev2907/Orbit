package com.orbit.backend.repository;

import com.orbit.backend.entity.EventTag;
import com.orbit.backend.entity.EventTagId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventTagRepository extends JpaRepository<EventTag, EventTagId> {
	@Query(value = "SELECT tags.name FROM tags JOIN event_tags ON event_tags.tag_id = tags.id "
			+ "WHERE event_tags.event_id = :eventId ORDER BY tags.name ASC", nativeQuery = true)
	List<String> findTagNamesByEventId(@Param("eventId") UUID eventId);

	@Query(value = "SELECT event_tags.event_id, tags.name FROM tags JOIN event_tags ON event_tags.tag_id = tags.id "
			+ "WHERE event_tags.event_id IN (:eventIds) ORDER BY tags.name ASC", nativeQuery = true)
	List<Object[]> findTagNamesByEventIds(@Param("eventIds") List<UUID> eventIds);

	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM EventTag tag WHERE tag.eventId = :eventId")
	void deleteAllByEventId(@Param("eventId") UUID eventId);
}
