package io.github.moorehaww.taskmanager.exception;

import io.github.moorehaww.taskmanager.entity.User;
import io.github.moorehaww.taskmanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/** A real H2 unique violation (the race the email pre-check cannot see) must not put the email in any log line. */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class ConstraintViolationLoggingTest {

	private static final String EMAIL = "private.person@example.com";

	@Autowired
	UserRepository users;
	@Autowired
	GlobalExceptionHandler handler;

	@Test
	void logsTheConstraintNameButNeverTheValue(CapturedOutput output) {
		users.saveAndFlush(new User("First", EMAIL));
		DataIntegrityViolationException violation = null;
		try {
			users.saveAndFlush(new User("Second", EMAIL));
			fail("expected a unique-constraint violation");
		}
		catch (DataIntegrityViolationException ex) {
			violation = ex;
		}

		ProblemDetail body = handler.handleDataIntegrity(violation);

		assertThat(body.getStatus()).isEqualTo(409);
		assertThat(output.getOut() + output.getErr())
				.containsIgnoringCase("uk_users_email")
				.doesNotContain(EMAIL);
	}
}
