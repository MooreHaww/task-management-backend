package io.github.moorehaww.taskmanager.service;

import io.github.moorehaww.taskmanager.dto.CreateTaskRequest;
import io.github.moorehaww.taskmanager.dto.TaskResponse;
import io.github.moorehaww.taskmanager.dto.UpdateTaskRequest;
import io.github.moorehaww.taskmanager.entity.Task;
import io.github.moorehaww.taskmanager.entity.TaskStatus;
import io.github.moorehaww.taskmanager.entity.User;
import io.github.moorehaww.taskmanager.exception.FieldValidationException;
import io.github.moorehaww.taskmanager.exception.NotFoundException;
import io.github.moorehaww.taskmanager.repository.TaskRepository;
import io.github.moorehaww.taskmanager.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

@Service
public class TaskService {

	private final TaskRepository tasks;
	private final UserRepository users;
	private final Clock clock;

	public TaskService(TaskRepository tasks, UserRepository users, Clock clock) {
		this.tasks = tasks;
		this.users = users;
		this.clock = clock;
	}

	@Transactional
	public TaskResponse create(Long userId, CreateTaskRequest request) {
		User user = users.findById(userId).orElseThrow(() -> userNotFound(userId));
		requireNotPast(request.dueDate());

		Task task = new Task(user);
		task.setTitle(request.title());
		task.setDescription(request.description());
		task.setStatus(request.status() != null ? request.status() : TaskStatus.TODO);
		task.setDueDate(request.dueDate());
		Instant now = now();
		task.setCreatedAt(now);
		task.setUpdatedAt(now);
		return TaskResponse.from(tasks.save(task));
	}

	@Transactional(readOnly = true)
	public Page<TaskResponse> list(Long userId, TaskStatus status, Pageable pageable) {
		// JPA query offsets are ints; a bigger page * size would fail deep in the query as a 500.
		if (pageable.isPaged() && pageable.getOffset() > Integer.MAX_VALUE) {
			throw new FieldValidationException("page", "is too large for the requested size");
		}
		if (!users.existsById(userId)) {
			throw userNotFound(userId);
		}
		// Rows tied on the client's sort key (e.g. status) need a unique last key, or pages can overlap or skip rows.
		if (pageable.isPaged() && pageable.getSort().getOrderFor("id") == null) {
			pageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
					pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id")));
		}
		Page<Task> page = status == null
				? tasks.findByUserId(userId, pageable)
				: tasks.findByUserIdAndStatus(userId, status, pageable);
		return page.map(TaskResponse::from);
	}

	@Transactional(readOnly = true)
	public TaskResponse get(Long userId, Long taskId) {
		return TaskResponse.from(findOwned(userId, taskId));
	}

	@Transactional
	public TaskResponse update(Long userId, Long taskId, UpdateTaskRequest request) {
		Task task = findOwned(userId, taskId);
		// Only a changed due date is checked, so tasks that are already overdue stay editable.
		if (!Objects.equals(request.dueDate(), task.getDueDate())) {
			requireNotPast(request.dueDate());
		}
		task.setTitle(request.title());
		task.setDescription(request.description());
		task.setStatus(request.status());
		task.setDueDate(request.dueDate());
		task.setUpdatedAt(now());
		return TaskResponse.from(task);
	}

	@Transactional
	public TaskResponse updateStatus(Long userId, Long taskId, TaskStatus status) {
		Task task = findOwned(userId, taskId);
		task.setStatus(status);
		task.setUpdatedAt(now());
		return TaskResponse.from(task);
	}

	@Transactional
	public void delete(Long userId, Long taskId) {
		tasks.delete(findOwned(userId, taskId));
	}

	// Another user's task is reported as not found, so callers cannot probe which task IDs exist.
	private Task findOwned(Long userId, Long taskId) {
		return tasks.findByIdAndUserId(taskId, userId)
				.orElseThrow(() -> new NotFoundException("Task " + taskId + " not found"));
	}

	private void requireNotPast(LocalDate dueDate) {
		if (dueDate != null && dueDate.isBefore(LocalDate.now(clock))) {
			throw new FieldValidationException("dueDate", "must be today or later");
		}
	}

	// The database keeps microseconds; truncating here makes write responses match later reads.
	private Instant now() {
		return clock.instant().truncatedTo(ChronoUnit.MICROS);
	}

	private static NotFoundException userNotFound(Long userId) {
		return new NotFoundException("User " + userId + " not found");
	}
}
