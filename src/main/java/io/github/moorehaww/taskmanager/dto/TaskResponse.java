package io.github.moorehaww.taskmanager.dto;

import io.github.moorehaww.taskmanager.entity.Task;
import io.github.moorehaww.taskmanager.entity.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
		Long id,
		String title,
		String description,
		TaskStatus status,
		LocalDate dueDate,
		Instant createdAt,
		Instant updatedAt) {

	public static TaskResponse from(Task task) {
		return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(),
				task.getDueDate(), task.getCreatedAt(), task.getUpdatedAt());
	}
}
