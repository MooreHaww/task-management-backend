package io.github.moorehaww.taskmanager.exception;

/** A business-rule failure on one request field; rendered as a 400 with the same errors list as bean validation. */
public class FieldValidationException extends RuntimeException {

	private final String field;

	public FieldValidationException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}
