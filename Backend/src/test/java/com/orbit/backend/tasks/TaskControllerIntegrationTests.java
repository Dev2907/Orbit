package com.orbit.backend.tasks;

import com.orbit.backend.entity.CalendarMembership;
import com.orbit.backend.entity.Event;
import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.TaskTag;
import com.orbit.backend.entity.Tag;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.EventRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskLinkRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.TaskTagRepository;
import com.orbit.backend.repository.UserRepository;
import com.orbit.backend.service.EventArchiveService;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskControllerIntegrationTests {

	private static final String PASSWORD = "orbit-task-integration-password";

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
	private EventArchiveService eventArchiveService;

	@Autowired
	private TaskLinkRepository taskLinkRepository;

	@Autowired
	private TaskTagRepository taskTagRepository;

	@Autowired
	private TagRepository tagRepository;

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
				.andExpect(jsonPath("$.events.length()").value(1)).andExpect(jsonPath("$.pastCount").value(1));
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
		Task selected = taskRepository.findAll().stream()
				.filter(task -> task.getName().equals("Read chapter 0")).findFirst().orElseThrow();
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

		mockMvc.perform(post("/api/tasks")
					.header("Authorization", "Bearer " + token)
					.contentType(MediaType.APPLICATION_JSON)
					.content(taskRequestWithEvent(event.getId())))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.eventId").value(event.getId().toString()));

		Task savedTask = taskRepository.findAll().getFirst();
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
