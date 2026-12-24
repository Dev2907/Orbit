package com.orbit.backend.repository;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class CalendarViewRepository {
    // Local dates use an exclusive end so an event ending at midnight stays on the previous day.
    private static final String EVENT_DATES = """
            event_dates AS (
                SELECT e.id, e.name, e.starts_at, e.ends_at,
                       CAST(e.starts_at AT TIME ZONE CAST(:zone AS text) AS date) AS start_day,
                       CAST((e.ends_at - interval '1 microsecond') AT TIME ZONE CAST(:zone AS text) AS date) AS end_day
                FROM events e JOIN calendars c ON c.id = e.calendar_id
                WHERE c.owner_user_id = :ownerId AND e.archived_at IS NULL
                  AND e.starts_at < (CAST(CAST(:start AS date) + CAST(:days AS integer) AS timestamp) AT TIME ZONE CAST(:zone AS text))
                  AND e.ends_at > (CAST(CAST(:start AS date) AS timestamp) AT TIME ZONE CAST(:zone AS text))
            )
            """;

    private final EntityManager entityManager;

    public CalendarViewRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Return up to three entries per day, with the total for each day. */
    public List<?> findDays(UUID ownerId, LocalDate start, int days, String zone, boolean includeMultiDay) {
        return entityManager.createNativeQuery("WITH " + EVENT_DATES + """
                , days AS (
                    SELECT CAST(:start AS date) + n AS day
                    FROM generate_series(0, CAST(:days AS integer) - 1) AS n
                ), items AS (
                    SELECT d.day, t.id, t.name, 'task' AS type, t.deadline_at AS item_time,
                           t.status, CAST(t.priority AS integer) AS priority
                    FROM days d
                    JOIN tasks t ON t.deadline_at >= (CAST(d.day AS timestamp) AT TIME ZONE CAST(:zone AS text))
                        AND t.deadline_at < (CAST(d.day + 1 AS timestamp) AT TIME ZONE CAST(:zone AS text))
                    JOIN calendars c ON c.id = t.calendar_id
                    WHERE c.owner_user_id = :ownerId AND t.archived_at IS NULL
                    UNION ALL
                    SELECT d.day, e.id, e.name, 'event', e.starts_at, NULL, NULL
                    FROM days d
                    JOIN event_dates e ON e.starts_at < (CAST(d.day + 1 AS timestamp) AT TIME ZONE CAST(:zone AS text))
                        AND e.ends_at > (CAST(d.day AS timestamp) AT TIME ZONE CAST(:zone AS text))
                    WHERE :includeMultiDay OR e.start_day = e.end_day
                ), ranked AS (
                    SELECT *, ROW_NUMBER() OVER (PARTITION BY day ORDER BY item_time, type, id) AS position,
                           COUNT(*) OVER (PARTITION BY day) AS total
                    FROM items
                )
                SELECT day, id, name, type,
                       CASE WHEN item_time < (CAST(day AS timestamp) AT TIME ZONE CAST(:zone AS text))
                            THEN NULL ELSE to_char(item_time AT TIME ZONE CAST(:zone AS text), 'HH24:MI') END,
                       status, priority, total
                FROM ranked WHERE position <= 3 ORDER BY day, position
                """)
                .setParameter("start", start)
                .setParameter("days", days)
                .setParameter("zone", zone)
                .setParameter("ownerId", ownerId)
                .setParameter("includeMultiDay", includeMultiDay)
                .getResultList();
    }

    /** Return each multi-day event once, with inclusive local date boundaries. */
    public List<?> findSpans(UUID ownerId, LocalDate start, int days, String zone) {
        return entityManager.createNativeQuery("WITH " + EVENT_DATES + """
                SELECT id, name, start_day, end_day
                FROM event_dates
                WHERE start_day < end_day
                ORDER BY starts_at, id
                """)
                .setParameter("ownerId", ownerId).setParameter("start", start).setParameter("days", days)
                .setParameter("zone", zone).getResultList();
    }

    /** Return a compact schedule preview without loading tags or linked records. */
    public List<?> findDayPreview(UUID ownerId, Instant start, Instant end, String zone, UUID excludedTask) {
        return entityManager.createNativeQuery("""
                WITH items AS (
                    SELECT t.id, t.name, 'task' AS type, t.deadline_at AS item_time
                    FROM tasks t JOIN calendars c ON c.id = t.calendar_id
                    WHERE c.owner_user_id = :ownerId AND t.archived_at IS NULL
                      AND t.deadline_at >= :start AND t.deadline_at < :end
                      AND (CAST(:excludedTask AS uuid) IS NULL OR t.id <> CAST(:excludedTask AS uuid))
                    UNION ALL
                    SELECT e.id, e.name, 'event', e.starts_at
                    FROM events e JOIN calendars c ON c.id = e.calendar_id
                    WHERE c.owner_user_id = :ownerId AND e.archived_at IS NULL
                      AND e.starts_at < :end AND e.ends_at > :start
                )
                SELECT id, name, type,
                       CASE WHEN item_time < :start THEN NULL
                            ELSE to_char(item_time AT TIME ZONE CAST(:zone AS text), 'HH24:MI') END,
                       COUNT(*) OVER () AS total
                FROM items ORDER BY item_time, type, id LIMIT 5
                """)
                .setParameter("ownerId", ownerId).setParameter("start", start).setParameter("end", end)
                .setParameter("zone", zone).setParameter("excludedTask", excludedTask).getResultList();
    }

    public Object[] countToday(UUID ownerId, Instant start, Instant end, Instant now, Instant soonEnd) {
        return (Object[]) entityManager.createNativeQuery("""
                SELECT
                  counts.today_tasks,
                  (SELECT COUNT(*) FROM events e JOIN calendars c ON c.id = e.calendar_id
                   WHERE c.owner_user_id = :ownerId AND e.archived_at IS NULL
                     AND e.starts_at < :end AND e.ends_at > :start),
                  counts.due_soon
                FROM (
                    SELECT COUNT(*) FILTER (WHERE t.deadline_at >= :start AND t.deadline_at < :end) AS today_tasks,
                           COUNT(*) FILTER (WHERE t.status = 'OPEN' AND t.deadline_at >= :now
                                            AND t.deadline_at < :soonEnd) AS due_soon
                    FROM tasks t JOIN calendars c ON c.id = t.calendar_id
                    WHERE c.owner_user_id = :ownerId AND t.archived_at IS NULL
                      AND t.deadline_at >= LEAST(CAST(:start AS timestamptz), CAST(:now AS timestamptz))
                      AND t.deadline_at < GREATEST(CAST(:end AS timestamptz), CAST(:soonEnd AS timestamptz))
                ) counts
                """)
                .setParameter("ownerId", ownerId).setParameter("start", start).setParameter("end", end)
                .setParameter("now", now).setParameter("soonEnd", soonEnd).getSingleResult();
    }

    public List<?> findUpcoming(UUID ownerId, Instant now, Instant until, String zone) {
        return entityManager.createNativeQuery("""
                WITH items AS (
                    SELECT t.id, t.name, 'task' AS type, t.deadline_at AS item_time, false AS ongoing
                    FROM tasks t JOIN calendars c ON c.id = t.calendar_id
                    WHERE c.owner_user_id = :ownerId AND t.archived_at IS NULL AND t.status = 'OPEN'
                      AND t.deadline_at >= :now AND t.deadline_at < :until
                    UNION ALL
                    SELECT e.id, e.name, 'event', e.starts_at, e.starts_at < :now
                    FROM events e JOIN calendars c ON c.id = e.calendar_id
                    WHERE c.owner_user_id = :ownerId AND e.archived_at IS NULL
                      AND e.ends_at > :now AND e.starts_at < :until
                )
                SELECT id, name, type, CAST(item_time AT TIME ZONE CAST(:zone AS text) AS date),
                       to_char(item_time AT TIME ZONE CAST(:zone AS text), 'HH24:MI'), ongoing
                FROM items ORDER BY GREATEST(item_time, :now), type, id LIMIT 3
                """)
                .setParameter("ownerId", ownerId).setParameter("now", now).setParameter("until", until)
                .setParameter("zone", zone).getResultList();
    }
}
