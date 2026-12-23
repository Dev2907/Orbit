package com.orbit.backend.controller;

import com.orbit.backend.dto.TaskCreateRequest;
import com.orbit.backend.dto.TaskResponse;
import com.orbit.backend.entity.User;
import java.util.UUID;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.orbit.backend.dto.TaskListResponse;
import org.springframework.web.server.ResponseStatusException;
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

    @GetMapping
    public TaskListResponse list(@RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "created") String sort,
            @RequestParam(defaultValue = "") String deadlineFrom,
            @RequestParam(defaultValue = "") String deadlineTo) {
        if (page < 0 || size < 1 || size > 50 || query.length() > 120
                || !List.of("all", "open", "completed").contains(status)
                || !List.of("created", "deadline", "priority").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid task list parameters");
        }
        LocalDate selectedFrom = parseDeadlineDate(deadlineFrom);
        LocalDate selectedTo = parseDeadlineDate(deadlineTo);
        if ((selectedFrom == null) != (selectedTo == null) || (selectedFrom != null && selectedTo.isBefore(selectedFrom))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid deadline range");
        }
        return taskService.list(authorizationService.requireCurrentUser(), query, status, page, size, sort, selectedFrom, selectedTo);
    }

    private LocalDate parseDeadlineDate(String value) {
        if (value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid deadline date", exception);
        }
    }

    public record CompletionRequest(boolean completed) {}

    @PatchMapping("/{taskId}/archive")
    public ResponseEntity<Void> archive(@PathVariable UUID taskId) {
        taskService.archive(taskId, authorizationService.requireCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{taskId}/restore")
    public ResponseEntity<Void> restore(@PathVariable UUID taskId) {
        taskService.restore(taskId, authorizationService.requireCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> delete(@PathVariable UUID taskId) {
        taskService.delete(taskId, authorizationService.requireCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{taskId}/completion")
    public ResponseEntity<Void> setCompletion(@PathVariable UUID taskId, @RequestBody CompletionRequest request) {
        taskService.setCompletion(taskId, request.completed(), authorizationService.requireCurrentUser());
        return ResponseEntity.noContent().build();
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
