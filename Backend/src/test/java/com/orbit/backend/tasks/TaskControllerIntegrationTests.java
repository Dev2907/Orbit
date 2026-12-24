package com.orbit.backend.tasks;

import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.EventTag;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.Tag;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.EventTagRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskLinkRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.TaskTagRepository;
import com.orbit.backend.repository.UserRepository;
import com.orbit.backend.service.EventArchiveService;
import com.orbit.backend.service.CalendarViewService;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskControllerIntegrationTests {
	@Autowired
	private CalendarViewService calendarViewService;

	private static final String PASSWORD = "orbit-task-integration-password";

    @Test
    void dayPreviewExcludesEditedTaskAndOtherUsers() throws Exception {
        User user = createUser();
        String token = accessToken(login(user));
        OrbitCalendar calendar = createCalendar(user);
        Instant start = Instant.parse("2030-01-14T18:30:00Z");
        Task edited = taskRepository.saveAndFlush(new Task(calendar, user, null, "Editing", null,
                start.plusSeconds(3600), null, 2, false));
        taskRepository.save(new Task(calendar, user, null, "Study", null, start.plusSeconds(7200), null, 2, false));
        eventRepository.save(new Event(calendar, user, "Viva", null, start.minusSeconds(3600), start.plusSeconds(3600), null));
        User other = createUser();
        taskRepository.save(new Task(createCalendar(other), other, null, "Private", null, start.plusSeconds(60), null, 2, false));

        mockMvc.perform(get("/api/calendar/day-preview").header("Authorization", "Bearer " + token)
                .param("date", "2030-01-15"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3));
        mockMvc.perform(get("/api/calendar/day-preview").header("Authorization", "Bearer " + token)
                .param("date", "2030-01-15").param("excludeTaskId", edited.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Viva"))
                .andExpect(jsonPath("$.items[1].name").value("Study"));
    }

    @Test
    void calendarReusesGridEntriesForTodayWithoutAnotherQuery() {
        User user = createUser();
        OrbitCalendar calendar = createCalendar(user);
        var today = Instant.now().atZone(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate();
        Instant deadline = today.atStartOfDay(java.time.ZoneId.of("Asia/Kolkata")).plusHours(12).toInstant();
        taskRepository.save(new Task(calendar, user, null, "Today", null, deadline, null, 2, false));
        entityManager.flush();
        var stats = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            var result = calendarViewService.getRange(user, today, 7);
            assertEquals(1, result.summary().todayItems().size());
            assertEquals(4, stats.getPrepareStatementCount());
        } finally {
            stats.setStatisticsEnabled(wasEnabled);
        }
    }

    @Test
    void calendarSummaryUsesLiveOwnedSchedule() throws Exception {
        User user = createUser();
        String token = accessToken(login(user));
        OrbitCalendar calendar = createCalendar(user);
        Instant now = Instant.now();
        var zone = java.time.ZoneId.of("Asia/Kolkata");
        var today = now.atZone(zone).toLocalDate();
        Instant deadline = now.plusSeconds(60);
        eventRepository.save(new Event(calendar, user, "Ongoing session", null,
                now.minusSeconds(3600), now.plusSeconds(3600), null));
        taskRepository.save(new Task(calendar, user, null, "Due soon", null, deadline, null, 3, false));
        Task archived = new Task(calendar, user, null, "Archived", null, deadline, null, 2, false);
        archived.archive(now);
        taskRepository.save(archived);
        User other = createUser();
        taskRepository.save(new Task(createCalendar(other), other, null, "Private", null, deadline, null, 2, false));
        int todayTasks = deadline.atZone(zone).toLocalDate().equals(today) ? 1 : 0;

        mockMvc.perform(get("/api/calendar").header("Authorization", "Bearer " + token)
                .param("start", "2030-01-15").param("days", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.date").value(today.toString()))
                .andExpect(jsonPath("$.summary.tasks").value(todayTasks))
                .andExpect(jsonPath("$.summary.events").value(1))
                .andExpect(jsonPath("$.summary.dueSoon").value(1))
                .andExpect(jsonPath("$.summary.upcoming.length()").value(2))
                .andExpect(jsonPath("$.summary.upcoming[0].name").value("Ongoing session"))
                .andExpect(jsonPath("$.summary.upcoming[0].ongoing").value(true))
                .andExpect(jsonPath("$.summary.upcoming[1].name").value("Due soon"));
    }

    @Test
    void calendarRangeReturnsBoundedOwnedEntriesAndDailyTotals() throws Exception {
        User user = createUser();
        String token = accessToken(login(user));
        OrbitCalendar calendar = createCalendar(user);
        Instant start = Instant.parse("2030-01-14T18:30:00Z");
        eventRepository.save(new Event(calendar, user, "Overnight", null,
                start.minusSeconds(3600), start.plusSeconds(3600), null));
        for (int i = 0; i < 4; i++) {
            taskRepository.save(new Task(calendar, user, null, "Task " + i, null,
                    start.plusSeconds(7200 + i), null, 2, false));
        }
        Task archived = new Task(calendar, user, null, "Archived", null, start, null, 2, false);
        archived.archive(start);
        taskRepository.save(archived);
        User other = createUser();
        OrbitCalendar otherCalendar = createCalendar(other);
        taskRepository.save(new Task(otherCalendar, other, null, "Private", null, start, null, 2, false));

        mockMvc.perform(get("/api/calendar").header("Authorization", "Bearer " + token)
                .param("start", "2030-01-15").param("days", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(1))
                .andExpect(jsonPath("$.days[0].date").value("2030-01-15"))
                .andExpect(jsonPath("$.days[0].total").value(4))
                .andExpect(jsonPath("$.days[0].items.length()").value(3))
                .andExpect(jsonPath("$.days[0].items[0].name").value("Task 0"))
                .andExpect(jsonPath("$.spans.length()").value(1))
                .andExpect(jsonPath("$.spans[0].name").value("Overnight"))
                .andExpect(jsonPath("$.spans[0].start").value("2030-01-14"))
                .andExpect(jsonPath("$.spans[0].end").value("2030-01-15"));
        mockMvc.perform(get("/api/calendar").header("Authorization", "Bearer " + token)
                .param("start", "2030-01-15").param("days", "43"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/calendar").param("start", "2030-01-15").param("days", "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loadsOwnedAgendaWithDailyCountsAndLinkedTasks() throws Exception {
        User user = createUser();
        String token = accessToken(login(user));
        OrbitCalendar calendar = createCalendar(user);
        Instant start = Instant.parse("2030-01-14T18:30:00Z");
        Instant end = Instant.parse("2030-01-15T18:30:00Z");
        Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Overnight", null,
                start.minusSeconds(3600), start.plusSeconds(3600), null));
        Task linked = taskRepository.save(new Task(calendar, user, event.getId(), "Prepare", null,
                null, null, 2, false));
        Task archivedLinked = new Task(calendar, user, event.getId(), "Archived preparation", null,
                null, null, 2, false);
        archivedLinked.archive(start);
        taskRepository.save(archivedLinked);
        Tag tag = tagRepository.save(new Tag(calendar, "Study"));
        taskTagRepository.save(new TaskTag(linked.getId(), tag.getId(), calendar.getId()));
        taskRepository.save(new Task(calendar, user, null, "Completed", null, start, null, 2, true));
        for (int i = 0; i < 20; i++) {
            taskRepository.save(new Task(calendar, user, null, "Task " + i, null,
                    start.plusSeconds(i + 1), null, 2, false));
        }
        taskRepository.save(new Task(calendar, user, null, "Tomorrow", null, end, null, 2, true));
        Task archived = new Task(calendar, user, null, "Archived", null, start, null, 2, true);
        archived.archive(start);
        taskRepository.save(archived);
        User other = createUser();
        OrbitCalendar otherCalendar = createCalendar(other);
        taskRepository.save(new Task(otherCalendar, other, null, "Private", null, start, null, 2, true));
        eventRepository.save(new Event(otherCalendar, other, "Private event", null, start, end, null));

        mockMvc.perform(get("/api/agenda").header("Authorization", "Bearer " + token)
                .param("date", "2030-01-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskTotal").value(21))
                .andExpect(jsonPath("$.completed").value(1))
                .andExpect(jsonPath("$.eventTotal").value(1))
                .andExpect(jsonPath("$.tasks.length()").value(20))
                .andExpect(jsonPath("$.events[0].name").value("Overnight"))
                .andExpect(jsonPath("$.relatedTasks.length()").value(1))
                .andExpect(jsonPath("$.relatedTasks[0].name").value("Prepare"))
                .andExpect(jsonPath("$.relatedTasks[0].tags[0]").value("Study"))
                .andExpect(jsonPath("$.hasMore").value(true));
        mockMvc.perform(get("/api/agenda").header("Authorization", "Bearer " + token)
                .param("date", "2030-01-15").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.events.length()").value(0))
                .andExpect(jsonPath("$.hasMore").value(false));
        mockMvc.perform(get("/api/agenda").header("Authorization", "Bearer " + token)
                .param("date", "2030-01-15").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/agenda").param("date", "2030-01-15"))
                .andExpect(status().isUnauthorized());
    }


	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private OrbitCalendarRepository calendarRepository;

	@Autowired
	private CalendarMembershipRepository membershipRepository;

	@Autowired
	private TaskRepository taskRepository;

	@Autowired
	private EventRepository eventRepository;

	@Autowired
	private EventTagRepository eventTagRepository;

	@Autowired
	private EventArchiveService eventArchiveService;

	@Autowired
	private TaskLinkRepository taskLinkRepository;

	@Autowired
	private TaskTagRepository taskTagRepository;

	@Autowired
	private TagRepository tagRepository;

	@Autowired
	private EntityManager entityManager;

	@Test
	void aggregatesArchiveCountsInOneStatementPerList() {
		User user = createUser();
		OrbitCalendar calendar = createCalendar(user);
		Instant now = Instant.parse("2030-01-15T12:00:00Z");
		taskRepository.save(new Task(calendar, user, null, "Open", null, null, null, 2, false));
		taskRepository.save(new Task(calendar, user, null, "Done", null, null, null, 2, true));
		Task archivedTask = new Task(calendar, user, null, "Archived", null, null, null, 2, true);
		archivedTask.archive(now);
		taskRepository.save(archivedTask);
		eventRepository.save(new Event(calendar, user, "Upcoming", null, now, now.plusSeconds(60), null));
		Event past = new Event(calendar, user, "Past", null, now.minusSeconds(120), now.minusSeconds(60), null);
		past.archive(now);
		eventRepository.save(past);
		entityManager.flush();
		entityManager.clear();

		var stats = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		boolean wasEnabled = stats.isStatisticsEnabled();
		stats.setStatisticsEnabled(true);
		try {
			stats.clear();
			var tasks = taskRepository.countTasks(user.getId(), false);
			assertEquals(2, tasks.getAllCount());
			assertEquals(1, tasks.getOpenCount());
			assertEquals(1, tasks.getCompletedCount());
			assertEquals(1, stats.getPrepareStatementCount());

			stats.clear();
			var archivedTasks = taskRepository.countTasks(user.getId(), true);
			assertEquals(1, archivedTasks.getAllCount());
			assertEquals(0, archivedTasks.getOpenCount());
			assertEquals(1, archivedTasks.getCompletedCount());
			assertEquals(1, stats.getPrepareStatementCount());

			stats.clear();
			var events = eventRepository.countEvents(user.getId(), now, false);
			assertEquals(1, events.getAllCount());
			assertEquals(1, events.getUpcomingCount());
			assertEquals(0, events.getPastCount());
			assertEquals(1, stats.getPrepareStatementCount());

			stats.clear();
			var archivedEvents = eventRepository.countEvents(user.getId(), now, true);
			assertEquals(1, archivedEvents.getAllCount());
			assertEquals(0, archivedEvents.getUpcomingCount());
			assertEquals(1, archivedEvents.getPastCount());
			assertEquals(1, stats.getPrepareStatementCount());
		} finally {
			stats.setStatisticsEnabled(wasEnabled);
		}
	}

	@Test
	void searchesFiltersAndRestoresArchivedEvents() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		User other = createUser();
		String otherAuth = "Bearer " + accessToken(login(other));
		OrbitCalendar calendar = createCalendar(user);
		Instant start = Instant.parse("2030-01-15T06:00:00Z");
		Event archived = new Event(calendar, user, "Database     viva", null, start, start.plusSeconds(3600), null);
		archived.archive(Instant.now());
		eventRepository.saveAndFlush(archived);
		Tag tag = tagRepository.saveAndFlush(new Tag(calendar, "Revision"));
		eventTagRepository.saveAndFlush(new EventTag(archived.getId(), tag.getId(), calendar.getId()));
		eventRepository.saveAndFlush(new Event(calendar, user, "Active viva", null, start, start.plusSeconds(3600), null));
		OrbitCalendar otherCalendar = createCalendar(other);
		Event privateEvent = new Event(otherCalendar, other, "Private viva", null, start, start.plusSeconds(3600), null);
		privateEvent.archive(Instant.now());
		eventRepository.saveAndFlush(privateEvent);

		mockMvc.perform(get("/api/events").header("Authorization", auth).param("query", "#ARCHIVED revision")
				.param("status", "upcoming").param("sort", "recent").param("size", "1")
				.param("dateFrom", "2030-01-15").param("dateTo", "2030-01-15"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.allCount").value(1)).andExpect(jsonPath("$.upcomingCount").value(1))
				.andExpect(jsonPath("$.events[0].id").value(archived.getId().toString()))
				.andExpect(jsonPath("$.events[0].archived").value(true));
		mockMvc.perform(get("/api/events").header("Authorization", auth).param("query", "Database     viva #archived"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
		mockMvc.perform(get("/api/events").header("Authorization", auth).param("query", "viva"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.events[0].archived").value(false));
		mockMvc.perform(get("/api/events/{id}", archived.getId()).header("Authorization", auth))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/events/{id}/restore", archived.getId()).header("Authorization", otherAuth))
				.andExpect(status().isBadRequest());
		mockMvc.perform(patch("/api/events/{id}/restore", archived.getId()).header("Authorization", auth))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/events").header("Authorization", auth).param("query", "#archived"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void archivedSearchPreservesSpacesInTaskNames() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Task task = new Task(calendar, user, null, "replace     all", null, null, null, 2, false);
		task.archive(Instant.now());
		taskRepository.saveAndFlush(task);

		for (String query : new String[]{"#archived replace     all", "replace     all #archived", "replace     #archived all"}) {
			mockMvc.perform(get("/api/tasks").header("Authorization", auth).param("query", query))
					.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
					.andExpect(jsonPath("$.tasks[0].id").value(task.getId().toString()));
		}
	}

	@Test
	void searchesAndFiltersArchivedTasksWithoutExposingOtherUsers() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant deadline = Instant.parse("2030-01-15T06:00:00Z");
		Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Database viva", null,
				deadline, deadline.plusSeconds(3600), null));
		Task archived = new Task(calendar, user, event.getId(), "Review chapter", null, deadline, null, 3, true);
		archived.archive(Instant.now());
		taskRepository.saveAndFlush(archived);
		Tag tag = tagRepository.saveAndFlush(new Tag(calendar, "Revision"));
		taskTagRepository.saveAndFlush(new TaskTag(archived.getId(), tag.getId(), calendar.getId()));
		taskRepository.saveAndFlush(new Task(calendar, user, null, "Review active", null, deadline, null, 2, false));
		User other = createUser();
		OrbitCalendar otherCalendar = createCalendar(other);
		Task privateTask = new Task(otherCalendar, other, null, "Review private", null, deadline, null, 2, true);
		privateTask.archive(Instant.now());
		taskRepository.saveAndFlush(privateTask);

		mockMvc.perform(get("/api/tasks").header("Authorization", auth).param("query", "#ARCHIVED revision")
				.param("status", "completed").param("sort", "priority").param("size", "1")
				.param("deadlineFrom", "2030-01-15").param("deadlineTo", "2030-01-15"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.allCount").value(1)).andExpect(jsonPath("$.completedCount").value(1))
				.andExpect(jsonPath("$.tasks[0].id").value(archived.getId().toString()))
				.andExpect(jsonPath("$.tasks[0].archived").value(true));
		for (String query : new String[]{"#archived", "Database viva #archived", "#archived Review chapter"}) {
			mockMvc.perform(get("/api/tasks").header("Authorization", auth).param("query", query))
					.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
					.andExpect(jsonPath("$.tasks[0].id").value(archived.getId().toString()));
		}
		mockMvc.perform(get("/api/tasks").header("Authorization", auth).param("query", "Review"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.tasks[0].archived").value(false));
		mockMvc.perform(get("/api/tasks/{id}", archived.getId()).header("Authorization", auth))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/tasks/{id}/restore", archived.getId())
				.header("Authorization", "Bearer " + accessToken(login(other)))).andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/tasks/{id}/restore", archived.getId()).header("Authorization", auth))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/tasks").header("Authorization", auth).param("query", "#archived"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void archivesOnlyOwnedEventsAndKeepsLinkedTasks() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		String otherAuth = "Bearer " + accessToken(login(createUser()));
		OrbitCalendar calendar = createCalendar(user);
		Instant start = Instant.now().plusSeconds(3600);
		Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Archive event", null, start, start.plusSeconds(3600), null));
		Task task = taskRepository.saveAndFlush(new Task(calendar, user, event.getId(), "Linked task", null, null, null, 2, false));

		mockMvc.perform(patch("/api/events/{id}/archive", event.getId()).header("Authorization", otherAuth))
				.andExpect(status().isBadRequest());
		mockMvc.perform(patch("/api/events/{id}/archive", event.getId()).header("Authorization", auth))
				.andExpect(status().isNoContent());
		entityManager.flush();
		entityManager.clear();
		assertNotNull(eventRepository.findById(event.getId()).orElseThrow().getArchivedAt());
		assertTrue(eventRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(event.getId(), user.getId()).isEmpty());
		assertEquals(event.getId(), taskRepository.findById(task.getId()).orElseThrow().getEventId());
		mockMvc.perform(get("/api/events").param("query", "Archive event").header("Authorization", auth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.events.length()").value(0));
	}

	@Test
	void archivesOnlyOwnedTasksAndRemovesThemFromActiveLists() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		String otherAuth = "Bearer " + accessToken(login(createUser()));
		OrbitCalendar calendar = createCalendar(user);
		Task task = taskRepository.saveAndFlush(new Task(calendar, user, null, "Archive me", null, null, null, 2, false));

		mockMvc.perform(patch("/api/tasks/{id}/archive", task.getId()).header("Authorization", otherAuth))
				.andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/tasks/{id}/archive", task.getId()).header("Authorization", auth))
				.andExpect(status().isNoContent());
		entityManager.flush();
		entityManager.clear();
		assertTrue(taskRepository.findById(task.getId()).isPresent());
		assertTrue(taskRepository.findByIdAndCalendar_Owner_IdAndArchivedAtIsNull(task.getId(), user.getId()).isEmpty());
		mockMvc.perform(get("/api/tasks").param("query", "Archive me").header("Authorization", auth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.tasks.length()").value(0));
	}

	@Test
	void deletesOwnedItemsAndKeepsTasksLinkedToDeletedEvents() throws Exception {
		User user = createUser();
		String auth = "Bearer " + accessToken(login(user));
		String otherAuth = "Bearer " + accessToken(login(createUser()));
		OrbitCalendar calendar = createCalendar(user);
		Instant start = Instant.now().plusSeconds(3600);
		Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Viva", null, start, start.plusSeconds(3600), null));
		Task task = taskRepository.saveAndFlush(new Task(calendar, user, event.getId(), "Prepare", null, null, null, 2, false));
		mockMvc.perform(delete("/api/events/{id}", event.getId()).header("Authorization", otherAuth)).andExpect(status().isBadRequest());
		mockMvc.perform(delete("/api/tasks/{id}", task.getId()).header("Authorization", otherAuth)).andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/events/{id}", event.getId()).header("Authorization", auth)).andExpect(status().isNoContent());
		entityManager.flush();
		entityManager.clear();
		assertEquals(null, taskRepository.findById(task.getId()).orElseThrow().getEventId());
		mockMvc.perform(delete("/api/tasks/{id}", task.getId()).header("Authorization", auth)).andExpect(status().isNoContent());
		assertTrue(taskRepository.findById(task.getId()).isEmpty());
	}

	@Test
	void readsAndUpdatesTasksAndEventsWithOwnershipChecks() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		User other = createUser();
		String otherToken = accessToken(login(other));
		String auth = "Bearer " + token;
		MvcResult taskResult = mockMvc.perform(post("/api/tasks").header("Authorization", auth)
				.contentType(MediaType.APPLICATION_JSON).content(validTaskRequest()))
				.andExpect(status().isCreated()).andReturn();
		UUID taskId = responseId(taskResult);
		mockMvc.perform(get("/api/tasks/{id}", taskId).header("Authorization", auth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Review linear algebra"));
		mockMvc.perform(put("/api/tasks/{id}", taskId).header("Authorization", auth)
				.contentType(MediaType.APPLICATION_JSON).content(validTaskRequest().replace("Review linear algebra", "Updated task")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated task"));
		mockMvc.perform(get("/api/tasks/{id}", taskId).header("Authorization", "Bearer " + otherToken))
				.andExpect(status().isNotFound());
		String eventRequest = """
				{"name":"Viva","startsAt":"2030-01-15T06:00:00Z","endsAt":"2030-01-15T07:00:00Z",
				 "tags":["Exam"],"links":[],"prepTasks":[]}
				""";
		MvcResult eventResult = mockMvc.perform(post("/api/events").header("Authorization", auth)
				.contentType(MediaType.APPLICATION_JSON).content(eventRequest))
				.andExpect(status().isCreated()).andReturn();
		UUID eventId = responseId(eventResult);
		mockMvc.perform(get("/api/events/{id}", eventId).header("Authorization", auth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.tags[0]").value("Exam"));
		mockMvc.perform(put("/api/events/{id}", eventId).header("Authorization", auth)
				.contentType(MediaType.APPLICATION_JSON).content(eventRequest.replace("Viva", "Updated viva")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated viva"));
		mockMvc.perform(get("/api/events/{id}", eventId).header("Authorization", "Bearer " + otherToken))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("EVENT_UNAVAILABLE"));
		mockMvc.perform(put("/api/events/{id}", eventId).header("Authorization", "Bearer " + otherToken)
				.contentType(MediaType.APPLICATION_JSON).content(eventRequest)).andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/events").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
				.content(eventRequest.replace("07:00", "05:00"))).andExpect(status().isBadRequest());
	}

	@Test
	void listQueriesDoNotGrowPerReturnedRow() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant start = Instant.now().plus(Duration.ofDays(2));
		for (int i = 0; i < 6; i++) {
			Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Event " + i, null,
					start.plusSeconds(i * 7200L), start.plusSeconds(i * 7200L + 3600), null));
			taskRepository.save(new Task(calendar, user, event.getId(), "Task " + i, null, null, null, 2, false));
		}
		entityManager.flush();
		var stats = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		boolean wasEnabled = stats.isStatisticsEnabled();
		stats.setStatisticsEnabled(true);
		try {
			for (String endpoint : new String[]{"/api/tasks", "/api/events"}) {
				long small = listStatementCount(stats, endpoint, token, 1);
				long large = listStatementCount(stats, endpoint, token, 5);
				assertTrue(large <= small + 1, endpoint + " queries grew from " + small + " to " + large);
			}
		} finally {
			stats.setStatisticsEnabled(wasEnabled);
		}
	}

	private long listStatementCount(org.hibernate.stat.Statistics stats, String endpoint, String token, int size) throws Exception {
		entityManager.clear();
		stats.clear();
		mockMvc.perform(get(endpoint).header("Authorization", "Bearer " + token)
				.param("size", Integer.toString(size))).andExpect(status().isOk())
				.andExpect(jsonPath("$." + (endpoint.equals("/api/tasks") ? "tasks" : "events") + ".length()").value(size));
		return stats.getPrepareStatementCount();
	}

	@Test
	void taskCreationRequiresAuthentication() throws Exception {
		mockMvc.perform(post("/api/tasks")
					.contentType(MediaType.APPLICATION_JSON)
					.content(validTaskRequest()))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/tasks/tags")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/events/selectable").param("query", "V"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/events/sidebar-counts")).andExpect(status().isUnauthorized());
	}

	@Test
	void searchesEventTagsAndFiltersByDateWithoutExposingOtherCalendars() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant start = Instant.parse("2030-01-15T06:00:00Z");
		Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Database viva", null,
				start, start.plusSeconds(3600), null));
		Tag tag = tagRepository.saveAndFlush(new Tag(calendar, "Revision"));
		eventTagRepository.saveAndFlush(new EventTag(event.getId(), tag.getId(), calendar.getId()));
		User other = createUser();
		OrbitCalendar otherCalendar = createCalendar(other);
		Event privateEvent = eventRepository.saveAndFlush(new Event(otherCalendar, other, "Private viva", null,
				start, start.plusSeconds(3600), null));
		Tag privateTag = tagRepository.saveAndFlush(new Tag(otherCalendar, "Revision"));
		eventTagRepository.saveAndFlush(new EventTag(privateEvent.getId(), privateTag.getId(), otherCalendar.getId()));
		mockMvc.perform(get("/api/events").header("Authorization", "Bearer " + token)
				.param("query", "revision").param("dateFrom", "2030-01-15").param("dateTo", "2030-01-15"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
				.andExpect(jsonPath("$.events[0].id").value(event.getId().toString()))
				.andExpect(jsonPath("$.events[0].tags[0]").value("Revision"));
		mockMvc.perform(get("/api/events").header("Authorization", "Bearer " + token)
				.param("dateFrom", "2030-01-16").param("dateTo", "2030-01-15"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/events").header("Authorization", "Bearer " + token)
				.param("dateFrom", "invalid"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void listsEventsAndCountsOpenTasksAndUpcomingOrCurrentEvents() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant now = Instant.now();
		eventRepository.save(new Event(calendar, user, "Viva", null,
				now.plus(Duration.ofDays(1)), now.plus(Duration.ofDays(1)).plusSeconds(3600), null));
		eventRepository.save(new Event(calendar, user, "Ongoing", null, now.minusSeconds(3600), now.plusSeconds(3600), null));
		eventRepository.save(new Event(calendar, user, "Past", null, now.minusSeconds(7200), now.minusSeconds(3600), null));
		taskRepository.save(new Task(calendar, user, null, "Open", null, now.plus(Duration.ofDays(5)), null, 2, false));
		taskRepository.save(new Task(calendar, user, null, "Done", null, null, null, 2, true));
		mockMvc.perform(get("/api/events").header("Authorization", "Bearer " + token).param("status", "upcoming").param("size", "1"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
				.andExpect(jsonPath("$.events.length()").value(1)).andExpect(jsonPath("$.allCount").value(3))
				.andExpect(jsonPath("$.upcomingCount").value(2)).andExpect(jsonPath("$.pastCount").value(1));
		mockMvc.perform(get("/api/events/sidebar-counts").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andExpect(jsonPath("$.taskCount").value(1))
				.andExpect(jsonPath("$.eventCount").value(2));
		mockMvc.perform(get("/api/events").param("size", "100").header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest());
	}

	@Test
	void listsOnlyRequestedPageAndSearchesAcrossAllTasks() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant eventStart = Instant.now().plus(Duration.ofDays(1));
		Event event = eventRepository.saveAndFlush(new Event(calendar, user, "Project planning", null,
				eventStart, eventStart.plus(Duration.ofHours(1)), null));
		Task eventTask = taskRepository.save(new Task(calendar, user, event.getId(), "Read chapter 0", null,
				 null, null, 2, false));
		for (int index = 1; index < 12; index++) {
			taskRepository.save(new Task(calendar, user, null, "Read chapter " + index, null,
				 null, null, 2, index == 11));
		}
		Tag tag = tagRepository.save(new Tag(calendar, "backend"));
		taskTagRepository.save(new TaskTag(eventTask.getId(), tag.getId(), calendar.getId()));
		User other = createUser();
		OrbitCalendar otherCalendar = createCalendar(other);
		taskRepository.save(new Task(otherCalendar, other, null, "Read private chapter", null,
				null, null, 2, false));
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("page", "1").param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.tasks.length()").value(2))
			.andExpect(jsonPath("$.total").value(12))
			.andExpect(jsonPath("$.openCount").value(11))
			.andExpect(jsonPath("$.completedCount").value(1));
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("query", "chapter 11").param("status", "completed"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.tasks.length()").value(1))
			.andExpect(jsonPath("$.total").value(1));
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("query", "Project planning"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.tasks[0].eventName").value("Project planning"));
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("query", "backend"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.tasks[0].name").value("Read chapter 0"));
		Task selected = eventTask;
		mockMvc.perform(patch("/api/tasks/{taskId}/completion", selected.getId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"completed\":true}"))
			.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("status", "completed"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.total").value(2));
		mockMvc.perform(patch("/api/tasks/{taskId}/completion", selected.getId())
				.header("Authorization", "Bearer " + accessToken(login(other)))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"completed\":false}"))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)
				.param("size", "100"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void searchesBySingleCharacterReturnsAtMostTenEventsAndOmitsArchivedEvents() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant now = Instant.now();
		for (int index = 0; index < 11; index++) {
			Instant startsAt = now.plus(Duration.ofHours(index + 1));
			eventRepository.save(new Event(
					calendar, user, "Viva event " + index, null, startsAt, startsAt.plus(Duration.ofHours(1)), null));
		}
		User otherUser = createUser();
		OrbitCalendar otherCalendar = createCalendar(otherUser);
		Instant otherEventStart = now.plus(Duration.ofDays(2));
		eventRepository.save(new Event(
				otherCalendar, otherUser, "Zebra viva", null, otherEventStart,
				otherEventStart.plus(Duration.ofHours(1)), null));
		Instant archivedStart = now.minus(Duration.ofDays(31));
		eventRepository.saveAndFlush(new Event(
				calendar, user, "Archived Viva event", null, archivedStart,
				archivedStart.plus(Duration.ofHours(1)), null));
		eventArchiveService.archiveEndedEvents();

		mockMvc.perform(get("/api/events/selectable")
					.header("Authorization", "Bearer " + token)
					.param("query", "V"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("Viva event 0"))
				.andExpect(jsonPath("$[9].id").exists())
				.andExpect(jsonPath("$[10].id").doesNotExist())
				.andReturn();

		mockMvc.perform(get("/api/events/selectable")
					.header("Authorization", "Bearer " + token)
					.param("query", "Z"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void createsTaskLinkedToAnAvailableEvent() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant startsAt = Instant.now().plus(Duration.ofDays(1));
		Event event = eventRepository.saveAndFlush(new Event(
				calendar, user, "Database viva", null, startsAt, startsAt.plus(Duration.ofHours(1)), null));

		MvcResult result = mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content(taskRequestWithEvent(event.getId())))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.eventId").value(event.getId().toString())).andReturn();

		Task savedTask = taskRepository.findById(responseId(result)).orElseThrow();
		assertEquals(event.getId(), savedTask.getEventId());
	}

	@Test
	void rejectsLinkingTaskToAnArchivedEvent() throws Exception {
		User user = createUser();
		String token = accessToken(login(user));
		OrbitCalendar calendar = createCalendar(user);
		Instant startsAt = Instant.now().minus(Duration.ofDays(31));
		Event event = eventRepository.saveAndFlush(new Event(
				calendar, user, "Archived viva", null, startsAt, startsAt.plus(Duration.ofHours(1)), null));
		eventArchiveService.archiveEndedEvents();

		mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content(taskRequestWithEvent(event.getId())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("EVENT_UNAVAILABLE"));
	}

	@Test
	void rejectsLinkingTaskToAnEventInAnotherUsersCalendar() throws Exception {
		User user = createUser();
		User otherUser = createUser();
		String token = accessToken(login(user));
		OrbitCalendar otherCalendar = createCalendar(otherUser);
		Instant startsAt = Instant.now().plus(Duration.ofDays(1));
		Event event = eventRepository.saveAndFlush(new Event(
				otherCalendar, otherUser, "Private viva", null, startsAt, startsAt.plus(Duration.ofHours(1)), null));

		mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content(taskRequestWithEvent(event.getId())))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("EVENT_UNAVAILABLE"));
	}

	@Test
	void createsTaskAndPersistsItsLinksAndTagsInAuthenticatedUsersCalendar() throws Exception {
		User user = createUser();
		MvcResult login = login(user);
		String accessToken = accessToken(login);

		MvcResult result = mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + accessToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(validTaskRequest()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Review linear algebra"))
				.andExpect(jsonPath("$.priority").value(3))
				.andExpect(jsonPath("$.status").value("OPEN"))
				.andExpect(jsonPath("$.tags[0]").value("Exam"))
				.andExpect(jsonPath("$.tags[1]").value("Study"))
				.andExpect(jsonPath("$.links[0].label").value("Lecture notes"))
				.andReturn();

		String taskId = result.getResponse().getContentAsString()
				.replaceFirst(".*?\\\"id\\\":\\\"([^\\\"]+)\\\".*", "$1");
		Task task = taskRepository.findById(UUID.fromString(taskId)).orElseThrow();
		assertEquals(user.getId(), task.getCreatedBy().getId());
		OrbitCalendar calendar = calendarRepository.findFirstByOwner_IdOrderByCreatedAtAsc(user.getId()).orElseThrow();
		assertEquals("Personal", calendar.getName());
		assertEquals(1, membershipRepository.countByCalendarId(calendar.getId()));
		assertEquals(1, taskLinkRepository.findAllByTask_IdOrderByCreatedAtAsc(task.getId()).size());
		assertEquals(2, taskTagRepository.countByTaskId(task.getId()));
		assertEquals(2, tagRepository.countByCalendar_Id(calendar.getId()));
		mockMvc.perform(get("/api/tasks/tags").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0]").value("Exam"))
				.andExpect(jsonPath("$[1]").value("Study"));
	}

	@Test
	void rejectsInvalidTaskFields() throws Exception {
		User user = createUser();
		String invalidRequest = """
				{"name":" ","description":"","deadline":"2026-12-20T10:00:00Z","remindBeforeMinutes":-1,"priority":4,"tags":[],"links":[{"label":"One","url":"https://example.com/1"},{"label":"Two","url":"https://example.com/2"},{"label":"Three","url":"https://example.com/3"},{"label":"Four","url":"https://example.com/4"}]}
				""";

		mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + accessToken(login(user)))
					.contentType(MediaType.APPLICATION_JSON)
					.content(invalidRequest))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.fieldErrors.name").exists())
				.andExpect(jsonPath("$.fieldErrors.priority").exists())
				.andExpect(jsonPath("$.fieldErrors.links").exists());
	}

	@Test
	void createsTaskAsCompletedWhenRequested() throws Exception {
		User user = createUser();
		String request = validTaskRequest().replace("\"priority\":3,", "\"priority\":3,\"completed\":true,");

		MvcResult result = mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + accessToken(login(user)))
					.contentType(MediaType.APPLICATION_JSON)
					.content(request))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andReturn();

		String taskId = result.getResponse().getContentAsString()
				.replaceFirst(".*?\\\"id\\\":\\\"([^\\\"]+)\\\".*", "$1");
		Task task = taskRepository.findById(UUID.fromString(taskId)).orElseThrow();
		assertEquals("COMPLETED", task.getStatus());
	}

	private User createUser() {
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		return userRepository.saveAndFlush(new User(
				"task-" + suffix + "@example.com",
				"Task_" + suffix,
				passwordEncoder.encode(PASSWORD)));
	}

	private UUID responseId(MvcResult result) throws Exception {
		String id = result.getResponse().getContentAsString()
				.replaceFirst(".*?\\\"id\\\":\\\"([^\\\"]+)\\\".*", "$1");
		return UUID.fromString(id);
	}

	private OrbitCalendar createCalendar(User user) {
		OrbitCalendar calendar = calendarRepository.saveAndFlush(new OrbitCalendar(user, "Personal", "Asia/Kolkata"));
		membershipRepository.saveAndFlush(new CalendarMembership(calendar.getId(), user.getId(), "OWNER"));
		return calendar;
	}

	private String taskRequestWithEvent(UUID eventId) {
		return validTaskRequest().replace("\"tags\":", "\"eventId\":\"" + eventId + "\",\"tags\":");
	}

	private MvcResult login(User user) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"identifier":"%s","password":"%s"}
						""".formatted(user.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn();
	}

	private String accessToken(MvcResult loginResult) throws Exception {
		String body = loginResult.getResponse().getContentAsString();
		String token = body.replaceAll(".*\\\"accessToken\\\":\\\"([^\\\"]+)\\\".*", "$1");
		assertNotNull(token);
		assertTrue(token.startsWith("ey"));
		return token;
	}

	private String validTaskRequest() {
		return """
				{"name":"Review linear algebra","description":"Prepare before viva","deadline":"2026-12-20T10:00:00Z","remindBeforeMinutes":30,"priority":3,"tags":["Exam","Study","exam"],"links":[{"label":"Lecture notes","url":"https://example.com/notes"}]}
				""";
	}
}
