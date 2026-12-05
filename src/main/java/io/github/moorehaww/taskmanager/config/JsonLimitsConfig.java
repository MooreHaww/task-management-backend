package io.github.moorehaww.taskmanager.config;

import org.springframework.boot.jackson.autoconfigure.JsonFactoryBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.StreamReadConstraints;

@Configuration
public class JsonLimitsConfig {

	/** The largest valid task body is a few KB; anything far bigger is rejected while parsing, before it is buffered whole. */
	public static final long MAX_JSON_BODY_BYTES = 64 * 1024;

	@Bean
	JsonFactoryBuilderCustomizer jsonBodySizeLimit() {
		return builder -> builder.streamReadConstraints(
				StreamReadConstraints.builder().maxDocumentLength(MAX_JSON_BODY_BYTES).build());
	}
}
