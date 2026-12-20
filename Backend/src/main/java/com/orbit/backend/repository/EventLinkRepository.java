package com.orbit.backend.repository;

import com.orbit.backend.entity.EventLink;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventLinkRepository extends JpaRepository<EventLink, UUID> {
	List<EventLink> findAllByEventIdOrderByCreatedAtAsc(UUID eventId);
	void deleteAllByEventId(UUID eventId);
}
