package io.github.moorehaww.taskmanager.dto;

import io.github.moorehaww.taskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Full replacement: omitted optional fields are stored as null. */
public record UpdateTaskRequest(
		@NotBlank @Size(max = 200) String title,
		@Size(max = 2000) String description,
		@NotNull TaskStatus status,
		LocalDate dueDate) {
}
