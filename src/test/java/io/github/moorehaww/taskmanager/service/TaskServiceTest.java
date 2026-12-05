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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");
	private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);
	private static final LocalDate PAST = TODAY.minusDays(3);

	@Mock
	TaskRepository tasks;
	@Mock
	UserRepository users;

	TaskService service;
	User owner = new User("Ada", "ada@example.com");

	@BeforeEach
	void setUp() {
		service = new TaskService(tasks, users, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void createDefaultsStatusToTodoAndStampsTimes() {
		when(users.findById(1L)).thenReturn(Optional.of(owner));
		when(tasks.save(any())).thenAnswer(inv -> inv.getArgument(0));

		TaskResponse created = service.create(1L, new CreateTaskRequest("Write tests", null, null, TODAY));

		assertThat(created.status()).isEqualTo(TaskStatus.TODO);
		assertThat(created.dueDate()).isEqualTo(TODAY);
		assertThat(created.createdAt()).isEqualTo(NOW);
		assertThat(created.updatedAt()).isEqualTo(NOW);
	}

	@Test
	void createRejectsPastDueDate() {
		when(users.findById(1L)).thenReturn(Optional.of(owner));

		assertThatThrownBy(() -> service.create(1L, new CreateTaskRequest("Late", null, null, PAST)))
				.isInstanceOfSatisfying(FieldValidationException.class,
						e -> assertThat(e.getField()).isEqualTo("dueDate"));
	}

	@Test
	void createForUnknownUserIsNotFound() {
		when(users.findById(9L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.create(9L, new CreateTaskRequest("x", null, null, null)))
				.isInstanceOf(NotFoundException.class);
	}

	@Test
	void updateKeepingAnUnchangedPastDueDateIsAllowed() {
		givenTaskWithDueDate(PAST);

		TaskResponse updated = service.update(1L, 5L, new UpdateTaskRequest("Renamed", null, TaskStatus.DONE, PAST));

		assertThat(updated.title()).isEqualTo("Renamed");
		assertThat(updated.status()).isEqualTo(TaskStatus.DONE);
		assertThat(updated.updatedAt()).isEqualTo(NOW);
	}

	@Test
	void updateChangingToAnotherPastDateIsRejected() {
		givenTaskWithDueDate(PAST);

		assertThatThrownBy(() -> service.update(1L, 5L,
				new UpdateTaskRequest("t", null, TaskStatus.TODO, PAST.minusDays(1))))
				.isInstanceOf(FieldValidationException.class);
	}

	@Test
	void updateChangingToAFutureDateIsAllowed() {
		givenTaskWithDueDate(PAST);

		TaskResponse updated = service.update(1L, 5L, new UpdateTaskRequest("t", null, TaskStatus.TODO, TODAY.plusDays(7)));

		assertThat(updated.dueDate()).isEqualTo(TODAY.plusDays(7));
	}

	@Test
	void updateClearingTheDueDateIsAllowed() {
		givenTaskWithDueDate(PAST);

		TaskResponse updated = service.update(1L, 5L, new UpdateTaskRequest("t", null, TaskStatus.TODO, null));

		assertThat(updated.dueDate()).isNull();
	}

	@Test
	void statusPatchIgnoresAPastDueDate() {
		givenTaskWithDueDate(PAST);

		TaskResponse updated = service.updateStatus(1L, 5L, TaskStatus.IN_PROGRESS);

		assertThat(updated.status()).isEqualTo(TaskStatus.IN_PROGRESS);
		assertThat(updated.dueDate()).isEqualTo(PAST);
	}

	@Test
	void anotherUsersTaskIsNotFound() {
		when(tasks.findByIdAndUserId(5L, 2L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(2L, 5L)).isInstanceOf(NotFoundException.class);
	}

	@Test
	void listForUnknownUserIsNotFound() {
		when(users.existsById(9L)).thenReturn(false);

		assertThatThrownBy(() -> service.list(9L, null, Pageable.unpaged())).isInstanceOf(NotFoundException.class);
	}

	@Test
	void listAddsIdAsTiebreakerAfterTheClientSort() {
		when(users.existsById(1L)).thenReturn(true);
		when(tasks.findByUserId(eq(1L), any())).thenReturn(Page.empty());

		service.list(1L, null, PageRequest.of(2, 10, Sort.by("status")));

		ArgumentCaptor<Pageable> used = ArgumentCaptor.forClass(Pageable.class);
		verify(tasks).findByUserId(eq(1L), used.capture());
		assertThat(used.getValue().getPageNumber()).isEqualTo(2);
		assertThat(used.getValue().getPageSize()).isEqualTo(10);
		assertThat(used.getValue().getSort()).isEqualTo(Sort.by("status").and(Sort.by(Sort.Direction.DESC, "id")));
	}

	@Test
	void listKeepsASortThatAlreadyEndsWithId() {
		when(users.existsById(1L)).thenReturn(true);
		Pageable byIdDesc = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id"));
		when(tasks.findByUserIdAndStatus(1L, TaskStatus.DONE, byIdDesc)).thenReturn(Page.empty());

		service.list(1L, TaskStatus.DONE, byIdDesc);

		verify(tasks).findByUserIdAndStatus(1L, TaskStatus.DONE, byIdDesc);
	}

	@Test
	void pageOffsetBeyondIntRangeIsRejected() {
		assertThatThrownBy(() -> service.list(1L, null, PageRequest.of(Integer.MAX_VALUE, 100)))
				.isInstanceOfSatisfying(FieldValidationException.class, e -> assertThat(e.getField()).isEqualTo("page"));
	}

	@Test
	void deleteRemovesTheOwnedTask() {
		Task task = givenTaskWithDueDate(null);

		service.delete(1L, 5L);

		verify(tasks).delete(task);
	}

	private Task givenTaskWithDueDate(LocalDate dueDate) {
		Task task = new Task(owner);
		task.setTitle("Original");
		task.setStatus(TaskStatus.TODO);
		task.setDueDate(dueDate);
		task.setCreatedAt(NOW.minusSeconds(86_400));
		task.setUpdatedAt(NOW.minusSeconds(86_400));
		when(tasks.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(task));
		return task;
	}
}
