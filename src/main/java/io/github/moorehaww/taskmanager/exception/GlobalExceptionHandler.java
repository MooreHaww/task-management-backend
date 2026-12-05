package io.github.moorehaww.taskmanager.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamConstraintsException;
import tools.jackson.databind.exc.MismatchedInputException;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Every error leaves as an RFC 9457 ProblemDetail. Spring MVC's own failures (malformed JSON, type
 * mismatches, 405, 415, ...) come from the base class; validation failures add an "errors" list.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
	private static final String VALIDATION_FAILED = "Validation failed";

	public record FieldErrorItem(String field, String message) {
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail body = ex.getBody();
		body.setDetail(VALIDATION_FAILED);
		body.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
				.map(e -> new FieldErrorItem(e.getField(), e.getDefaultMessage()))
				.toList());
		return handleExceptionInternal(ex, body, headers, status, request);
	}

	// A known field with a value Jackson cannot convert (bad enum, bad date) gets the same errors list as
	// bean validation; JSON that cannot be parsed at all keeps the base class's plain 400.
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (ex.getCause() instanceof StreamConstraintsException) {
			ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, "Request body is too large");
			return handleExceptionInternal(ex, body, headers, HttpStatus.CONTENT_TOO_LARGE, request);
		}
		if (ex.getCause() instanceof MismatchedInputException cause && !cause.getPath().isEmpty()) {
			String field = cause.getPath().stream()
					.map(JacksonException.Reference::getPropertyName)
					.filter(Objects::nonNull)
					.collect(Collectors.joining("."));
			ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, VALIDATION_FAILED);
			body.setProperty("errors", List.of(new FieldErrorItem(field, invalidValueMessage(cause.getTargetType()))));
			return handleExceptionInternal(ex, body, headers, status, request);
		}
		return super.handleHttpMessageNotReadable(ex, headers, status, request);
	}

	private static String invalidValueMessage(Class<?> targetType) {
		if (targetType != null && targetType.isEnum()) {
			return "must be one of " + Arrays.toString(targetType.getEnumConstants());
		}
		return "has an invalid value";
	}

	@ExceptionHandler(FieldValidationException.class)
	ProblemDetail handleFieldValidation(FieldValidationException ex) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, VALIDATION_FAILED);
		body.setProperty("errors", List.of(new FieldErrorItem(ex.getField(), ex.getMessage())));
		return body;
	}

	@ExceptionHandler(NotFoundException.class)
	ProblemDetail handleNotFound(NotFoundException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler(ConflictException.class)
	ProblemDetail handleConflict(ConflictException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
	}

	// Backstop for races the service pre-checks cannot see, e.g. two simultaneous sign-ups with one email.
	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
		// Logged so a constraint broken by a bug (not a client race) still shows up. Only the constraint name:
		// the database message contains the offending value (e.g. a user's email).
		String constraint = ex.getCause() instanceof ConstraintViolationException cause && cause.getConstraintName() != null
				? cause.getConstraintName()
				: "unknown";
		log.warn("Data integrity violation mapped to 409 (constraint: {})", constraint);
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Request conflicts with existing data");
	}

	@ExceptionHandler(PropertyReferenceException.class)
	ProblemDetail handleUnknownSortProperty(PropertyReferenceException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Unknown sort property: " + ex.getPropertyName());
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unhandled exception", ex);
		return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
	}
}
