package io.github.moorehaww.taskmanager.controller;

import io.github.moorehaww.taskmanager.dto.UserResponse;
import io.github.moorehaww.taskmanager.exception.ConflictException;
import io.github.moorehaww.taskmanager.exception.NotFoundException;
import io.github.moorehaww.taskmanager.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

	@Autowired
	MockMvc mvc;
	@MockitoBean
	UserService userService;

	@Test
	void createReturns201WithLocation() throws Exception {
		when(userService.create(any())).thenReturn(new UserResponse(3L, "Ada", "ada@example.com"));

		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", endsWith("/api/users/3")))
				.andExpect(jsonPath("$.email").value("ada@example.com"));
	}

	@Test
	void invalidEmailIsA400WithFieldErrors() throws Exception {
		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Ada\",\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("email"));
	}

	@Test
	void duplicateEmailIsA409() throws Exception {
		when(userService.create(any())).thenThrow(new ConflictException("Email is already registered"));

		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("Email is already registered"));
	}

	@Test
	void concurrentDuplicateCaughtByTheDatabaseIsA409() throws Exception {
		when(userService.create(any())).thenThrow(new DataIntegrityViolationException("uk_users_email"));

		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("Request conflicts with existing data"));
	}

	@Test
	void unknownUserIsA404() throws Exception {
		when(userService.get(42L)).thenThrow(new NotFoundException("User 42 not found"));

		mvc.perform(get("/api/users/42")).andExpect(status().isNotFound());
	}
}
