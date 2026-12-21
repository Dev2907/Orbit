package com.orbit.backend.controller;

import com.orbit.backend.dto.TaskCreateRequest;
import com.orbit.backend.dto.TaskResponse;
import com.orbit.backend.entity.User;
import java.util.UUID;
import com.orbit.backend.service.AuthorizationService;
import com.orbit.backend.service.TaskService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

	private final TaskService taskService;
	private final AuthorizationService authorizationService;

	public TaskController(TaskService taskService, AuthorizationService authorizationService) {
		this.taskService = taskService;
		this.authorizationService = authorizationService;
	}

	@PostMapping
	public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskCreateRequest request) {
		User user = authorizationService.requireCurrentUser();
		return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(request, user));
	}

	@GetMapping("/{taskId}")
	public TaskResponse get(@PathVariable UUID taskId) {
		User user = authorizationService.requireCurrentUser();
		return taskService.get(taskId, user);
	}

	@PutMapping("/{taskId}")
	public TaskResponse update(@PathVariable UUID taskId, @Valid @RequestBody TaskCreateRequest request) {
		User user = authorizationService.requireCurrentUser();
		return taskService.update(taskId, request, user);
	}

	@GetMapping("/tags")
	public List<String> tags() {
		User user = authorizationService.requireCurrentUser();
		return taskService.getTags(user);
	}
}
