package io.github.moorehaww.taskmanager.service;

import io.github.moorehaww.taskmanager.dto.CreateUserRequest;
import io.github.moorehaww.taskmanager.dto.UserResponse;
import io.github.moorehaww.taskmanager.exception.ConflictException;
import io.github.moorehaww.taskmanager.exception.NotFoundException;
import io.github.moorehaww.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

	@Mock
	UserRepository users;
	@InjectMocks
	UserService service;

	@Test
	void createStoresTheEmailTrimmedAndLowercased() {
		when(users.existsByEmail("bob@example.com")).thenReturn(false);
		when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));

		UserResponse created = service.create(new CreateUserRequest("Bob", "  Bob@Example.COM "));

		assertThat(created.email()).isEqualTo("bob@example.com");
	}

	@Test
	void duplicateEmailDifferingOnlyInCaseIsAConflict() {
		when(users.existsByEmail("bob@example.com")).thenReturn(true);

		assertThatThrownBy(() -> service.create(new CreateUserRequest("Bob", "BOB@example.com")))
				.isInstanceOf(ConflictException.class);
		verify(users, never()).save(any());
	}

	@Test
	void unknownUserIsNotFound() {
		when(users.findById(7L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(7L)).isInstanceOf(NotFoundException.class);
	}
}
