package io.github.moorehaww.taskmanager.controller;

import io.github.moorehaww.taskmanager.dto.CreateTaskRequest;
import io.github.moorehaww.taskmanager.dto.TaskResponse;
import io.github.moorehaww.taskmanager.entity.TaskStatus;
import io.github.moorehaww.taskmanager.exception.FieldValidationException;
import io.github.moorehaww.taskmanager.exception.NotFoundException;
import io.github.moorehaww.taskmanager.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TaskController.class)
class TaskControllerTest {

	private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

	@Autowired
	MockMvc mvc;
	@MockitoBean
	TaskService taskService;

	@Test
	void createReturns201WithLocationAndFullBody() throws Exception {
		when(taskService.create(eq(1L), any(CreateTaskRequest.class))).thenReturn(
				new TaskResponse(10L, "Write tests", null, TaskStatus.TODO, LocalDate.of(2026, 12, 31), NOW, NOW));

		mvc.perform(post("/api/users/1/tasks").contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"Write tests\",\"dueDate\":\"2026-12-31\"}"))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", endsWith("/api/users/1/tasks/10")))
				.andExpect(jsonPath("$.id").value(10))
				.andExpect(jsonPath("$.status").value("TODO"))
				.andExpect(jsonPath("$.dueDate").value("2026-12-31"))
				.andExpect(jsonPath("$.createdAt").value("2026-12-05T10:00:00Z"))
				.andExpect(jsonPath("$.description").isEmpty());
	}

	@Test
	void blankTitleIsA400WithFieldErrors() throws Exception {
		mvc.perform(post("/api/users/1/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Validation failed"))
				.andExpect(jsonPath("$.errors[0].field").value("title"));
	}

	@Test
	void invalidStatusInBodyIsA400NamingTheFieldAndAllowedValues() throws Exception {
		mvc.perform(post("/api/users/1/tasks").contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"t\",\"status\":\"FINISHED\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Validation failed"))
				.andExpect(jsonPath("$.errors[0].field").value("status"))
				.andExpect(jsonPath("$.errors[0].message").value("must be one of [TODO, IN_PROGRESS, DONE]"));
	}

	@Test
	void invalidDateInBodyIsA400NamingTheField() throws Exception {
		mvc.perform(post("/api/users/1/tasks").contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"t\",\"dueDate\":\"2026-13-45\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("dueDate"))
				.andExpect(jsonPath("$.errors[0].message").value("has an invalid value"));
	}

	@Test
	void unparseableJsonIsAPlain400() throws Exception {
		mvc.perform(post("/api/users/1/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.errors").doesNotExist());
	}

	@Test
	void invalidStatusFilterIsA400() throws Exception {
		mvc.perform(get("/api/users/1/tasks").param("status", "FINISHED"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void nonNumericPathIdIsA400() throws Exception {
		mvc.perform(get("/api/users/1/tasks/abc"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void putWithoutStatusIsA400() throws Exception {
		mvc.perform(put("/api/users/1/tasks/5").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"t\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("status"));
	}

	@Test
	void serviceDueDateRuleUsesTheSameErrorShape() throws Exception {
		when(taskService.update(eq(1L), eq(5L), any()))
				.thenThrow(new FieldValidationException("dueDate", "must be today or later"));

		mvc.perform(put("/api/users/1/tasks/5").contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"t\",\"status\":\"TODO\",\"dueDate\":\"2020-01-01\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Validation failed"))
				.andExpect(jsonPath("$.errors[0].field").value("dueDate"))
				.andExpect(jsonPath("$.errors[0].message").value("must be today or later"));
	}

	@Test
	void patchWithoutStatusIsA400() throws Exception {
		mvc.perform(patch("/api/users/1/tasks/5/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("status"));
	}

	@Test
	void missingTaskIsA404ProblemDetail() throws Exception {
		when(taskService.get(1L, 99L)).thenThrow(new NotFoundException("Task 99 not found"));

		mvc.perform(get("/api/users/1/tasks/99"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.detail").value("Task 99 not found"));
	}

	@Test
	void unexpectedErrorIsA500WithoutInternals() throws Exception {
		when(taskService.get(1L, 1L)).thenThrow(new IllegalStateException("db password is hunter2"));

		mvc.perform(get("/api/users/1/tasks/1"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.detail").value("Unexpected error"));
	}

	@Test
	void deleteReturns204() throws Exception {
		mvc.perform(delete("/api/users/1/tasks/5")).andExpect(status().isNoContent());
	}
}
