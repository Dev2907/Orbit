package com.orbit.backend.tasks;

import com.orbit.backend.entity.OrbitCalendar;
import com.orbit.backend.entity.Task;
import com.orbit.backend.entity.User;
import com.orbit.backend.repository.CalendarMembershipRepository;
import com.orbit.backend.repository.OrbitCalendarRepository;
import com.orbit.backend.repository.TagRepository;
import com.orbit.backend.repository.TaskLinkRepository;
import com.orbit.backend.repository.TaskRepository;
import com.orbit.backend.repository.TaskTagRepository;
import com.orbit.backend.repository.UserRepository;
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
