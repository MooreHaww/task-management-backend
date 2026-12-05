package io.github.moorehaww.taskmanager.repository;

import io.github.moorehaww.taskmanager.entity.Task;
import io.github.moorehaww.taskmanager.entity.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

	Optional<Task> findByIdAndUserId(Long id, Long userId);

	Page<Task> findByUserId(Long userId, Pageable pageable);

	Page<Task> findByUserIdAndStatus(Long userId, TaskStatus status, Pageable pageable);
}
