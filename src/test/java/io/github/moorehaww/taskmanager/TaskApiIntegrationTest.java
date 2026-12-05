package io.github.moorehaww.taskmanager;

import com.jayway.jsonpath.JsonPath;
import io.github.moorehaww.taskmanager.repository.TaskRepository;
import io.github.moorehaww.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real Flyway schema, JPA mapping and HTTP layer against in-memory H2. */
@SpringBootTest
@AutoConfigureMockMvc
class TaskApiIntegrationTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	UserRepository userRepository;
	@Autowired
	TaskRepository taskRepository;

	@Test
	void emailIsStoredLowercasedAndDuplicatesConflict() throws Exception {
		String local = "Ada" + UUID.randomUUID();
		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content(userJson(local + "@Example.com")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(local.toLowerCase() + "@example.com"));

		mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
						.content(userJson(local.toLowerCase() + "@example.com")))
				.andExpect(status().isConflict());
	}

	@Test
	void fullTaskLifecycle() throws Exception {
		long owner = createUser();
		long other = createUser();
		String tasks = "/api/users/" + owner + "/tasks";

		long first = id(mvc.perform(post(tasks).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"First\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("TODO")));
		long second = id(mvc.perform(post(tasks).contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Second\",\"status\":\"IN_PROGRESS\"}")));
		long third = id(mvc.perform(post(tasks).contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Third\",\"dueDate\":\"2099-01-01\"}")));

		// Paging: stable DTO shape, newest first by default.
		mvc.perform(get(tasks).param("size", "2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].id").value(third))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(2));

		mvc.perform(get(tasks).param("size", "500"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.size").value(100));

		mvc.perform(get(tasks).param("status", "IN_PROGRESS"))
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(second));

		mvc.perform(get(tasks).param("sort", "bogus"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", startsWith("Unknown sort property")));

		// Due-date rule and full replacement.
		mvc.perform(put(tasks + "/" + first).contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"First\",\"status\":\"TODO\",\"dueDate\":\"2000-01-01\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("dueDate"));

		mvc.perform(put(tasks + "/" + first).contentType(MediaType.APPLICATION_JSON)
						.content("{\"title\":\"First, renamed\",\"status\":\"DONE\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("First, renamed"))
				.andExpect(jsonPath("$.description").isEmpty());

		mvc.perform(patch(tasks + "/" + second + "/status").contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"DONE\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DONE"));

		// Another user cannot see or delete the owner's tasks.
		mvc.perform(get("/api/users/" + other + "/tasks/" + first)).andExpect(status().isNotFound());
		mvc.perform(delete("/api/users/" + other + "/tasks/" + first)).andExpect(status().isNotFound());

		mvc.perform(delete(tasks + "/" + first)).andExpect(status().isNoContent());
		mvc.perform(get(tasks + "/" + first)).andExpect(status().isNotFound());
	}

	@Test
	void unknownUserIsNotFound() throws Exception {
		mvc.perform(get("/api/users/999999/tasks")).andExpect(status().isNotFound());
		mvc.perform(post("/api/users/999999/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void deletingAUserCascadesToTheirTasks() throws Exception {
		long owner = createUser();
		mvc.perform(post("/api/users/" + owner + "/tasks").contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Doomed\"}")).andExpect(status().isCreated());

		userRepository.deleteById(owner);

		assertThat(taskRepository.findByUserId(owner, Pageable.unpaged()).getTotalElements()).isZero();
	}

	@Test
	void oversizedBodyIsRejectedWith413() throws Exception {
		long owner = createUser();
		String body = "{\"title\":\"t\",\"description\":\"" + "x".repeat(100_000) + "\"}";

		mvc.perform(post("/api/users/" + owner + "/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().is(413))
				.andExpect(jsonPath("$.detail").value("Request body is too large"));
	}

	@Test
	void hugePageNumberIsA400NotA500() throws Exception {
		long owner = createUser();

		mvc.perform(get("/api/users/" + owner + "/tasks").param("page", "2147483647").param("size", "100"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("page"));
	}

	@Test
	void openApiDocumentsCreatesAs201AndJsonResponses() throws Exception {
		mvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/users'].post.responses['201']").exists())
				.andExpect(jsonPath("$.paths['/api/users'].post.responses['200']").doesNotExist())
				.andExpect(jsonPath("$.paths['/api/users/{userId}/tasks'].post.responses['201'].content['application/json']").exists())
				.andExpect(jsonPath("$.paths['/api/users/{userId}/tasks'].post.responses['200']").doesNotExist())
				.andExpect(jsonPath("$.paths['/api/users/{userId}/tasks'].get.responses['200'].content['application/json']").exists())
				.andExpect(jsonPath("$.paths['/api/users/{userId}/tasks'].get.responses['200'].content['*/*']").doesNotExist());
	}

	private long createUser() throws Exception {
		return id(mvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
				.content(userJson(UUID.randomUUID() + "@example.com"))).andExpect(status().isCreated()));
	}

	private static String userJson(String email) {
		return "{\"name\":\"Test User\",\"email\":\"" + email + "\"}";
	}

	private static long id(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}
}
