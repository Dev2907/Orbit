package com.orbit.backend.repository;

import com.orbit.backend.entity.EventTag;
import com.orbit.backend.entity.EventTagId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventTagRepository extends JpaRepository<EventTag, EventTagId> {
}
