package io.github.moorehaww.taskmanager.controller;

import io.github.moorehaww.taskmanager.dto.CreateTaskRequest;
import io.github.moorehaww.taskmanager.dto.TaskResponse;
import io.github.moorehaww.taskmanager.dto.UpdateStatusRequest;
import io.github.moorehaww.taskmanager.dto.UpdateTaskRequest;
import io.github.moorehaww.taskmanager.entity.TaskStatus;
import io.github.moorehaww.taskmanager.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/users/{userId}/tasks")
@Tag(name = "Tasks")
public class TaskController {

	private final TaskService taskService;

	public TaskController(TaskService taskService) {
		this.taskService = taskService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED) // ResponseEntity sets the status at runtime; this tells Swagger it is 201.
	@Operation(summary = "Create a task",
			description = "status defaults to TODO; dueDate must be today or later (UTC). Not safe to retry.")
	public ResponseEntity<TaskResponse> create(@PathVariable Long userId,
			@Valid @RequestBody CreateTaskRequest request) {
		TaskResponse task = taskService.create(userId, request);
		return ResponseEntity
				.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(task.id()).toUri())
				.body(task);
	}

	@GetMapping
	@Operation(summary = "List a user's tasks", description = "Paged (max size 100), newest first by default.")
	public Page<TaskResponse> list(@PathVariable Long userId,
			@RequestParam(required = false) TaskStatus status,
			@ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return taskService.list(userId, status, pageable);
	}

	@GetMapping("/{taskId}")
	@Operation(summary = "Get a task")
	public TaskResponse get(@PathVariable Long userId, @PathVariable Long taskId) {
		return taskService.get(userId, taskId);
	}

	@PutMapping("/{taskId}")
	@Operation(summary = "Replace a task",
			description = "Omitted optional fields are cleared. dueDate is only checked when it changes.")
	public TaskResponse update(@PathVariable Long userId, @PathVariable Long taskId,
			@Valid @RequestBody UpdateTaskRequest request) {
		return taskService.update(userId, taskId, request);
	}

	@PatchMapping("/{taskId}/status")
	@Operation(summary = "Change a task's status")
	public TaskResponse updateStatus(@PathVariable Long userId, @PathVariable Long taskId,
			@Valid @RequestBody UpdateStatusRequest request) {
		return taskService.updateStatus(userId, taskId, request.status());
	}

	@DeleteMapping("/{taskId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a task")
	public void delete(@PathVariable Long userId, @PathVariable Long taskId) {
		taskService.delete(userId, taskId);
	}
}
