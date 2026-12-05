package io.github.moorehaww.taskmanager.service;

import io.github.moorehaww.taskmanager.dto.CreateUserRequest;
import io.github.moorehaww.taskmanager.dto.UserResponse;
import io.github.moorehaww.taskmanager.entity.User;
import io.github.moorehaww.taskmanager.exception.ConflictException;
import io.github.moorehaww.taskmanager.exception.NotFoundException;
import io.github.moorehaww.taskmanager.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

	private final UserRepository users;

	public UserService(UserRepository users) {
		this.users = users;
	}

	@Transactional
	public UserResponse create(CreateUserRequest request) {
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		// The unique constraint still guards concurrent creates; the handler maps that violation to 409 too.
		if (users.existsByEmail(email)) {
			throw new ConflictException("Email is already registered");
		}
		return UserResponse.from(users.save(new User(request.name(), email)));
	}

	@Transactional(readOnly = true)
	public UserResponse get(Long id) {
		return users.findById(id)
				.map(UserResponse::from)
				.orElseThrow(() -> new NotFoundException("User " + id + " not found"));
	}
}
