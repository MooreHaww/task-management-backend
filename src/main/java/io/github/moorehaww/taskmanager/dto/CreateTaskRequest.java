package io.github.moorehaww.taskmanager.dto;

import io.github.moorehaww.taskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** status defaults to TODO when omitted; the dueDate rule is checked in TaskService against the UTC Clock. */
public record CreateTaskRequest(
		@NotBlank @Size(max = 200) String title,
		@Size(max = 2000) String description,
		TaskStatus status,
		LocalDate dueDate) {
}
