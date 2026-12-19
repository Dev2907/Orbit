package com.orbit.backend.repository;

import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.CalendarMembershipId;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalendarMembershipRepository extends JpaRepository<CalendarMembership, CalendarMembershipId> {
	long countByCalendarId(UUID calendarId);
}
