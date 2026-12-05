package io.github.moorehaww.taskmanager.controller;

import io.github.moorehaww.taskmanager.dto.CreateUserRequest;
import io.github.moorehaww.taskmanager.dto.UserResponse;
import io.github.moorehaww.taskmanager.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users")
public class UserController {

	private final UserService userService;

	public UserController(UserService userService) {
		this.userService = userService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED) // ResponseEntity sets the status at runtime; this tells Swagger it is 201.
	@Operation(summary = "Create a user", description = "Email is stored lowercased and must be unique. Not safe to retry.")
	public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
		UserResponse user = userService.create(request);
		return ResponseEntity
				.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(user.id()).toUri())
				.body(user);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Get a user")
	public UserResponse get(@PathVariable Long id) {
		return userService.get(id);
	}
}
