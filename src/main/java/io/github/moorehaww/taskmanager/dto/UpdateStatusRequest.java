package io.github.moorehaww.taskmanager.dto;

import io.github.moorehaww.taskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull TaskStatus status) {
}
