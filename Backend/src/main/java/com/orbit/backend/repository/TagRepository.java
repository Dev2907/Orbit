package com.orbit.backend.repository;

import com.orbit.backend.entity.Tag;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, UUID> {
	Optional<Tag> findByCalendar_IdAndNameIgnoreCase(UUID calendarId, String name);

	long countByCalendar_Id(UUID calendarId);
}
