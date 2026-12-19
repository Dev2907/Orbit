package com.orbit.backend.repository;

import com.orbit.backend.entity.OrbitCalendar;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrbitCalendarRepository extends JpaRepository<OrbitCalendar, UUID> {
	Optional<OrbitCalendar> findFirstByOwner_IdOrderByCreatedAtAsc(UUID ownerId);
}
