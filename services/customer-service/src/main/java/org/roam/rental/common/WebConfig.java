package org.roam.rental.common;

import java.time.LocalDateTime;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.annotation.JsonFormat;

@Configuration
public class WebConfig {

    /** The API's datetime format: local time at the branch, no zone, no seconds — 2026-10-16T10:00. */
    public static final String LOCAL_DATE_TIME = "yyyy-MM-dd'T'HH:mm";

    // LocalDateTime is written as 2026-10-16T10:00 (no seconds) in every JSON response.
    @Bean
    JsonMapperBuilderCustomizer localDateTimeFormat() {
        return builder -> builder.withConfigOverride(LocalDateTime.class,
                override -> override.setFormat(JsonFormat.Value.forPattern(LOCAL_DATE_TIME)));
    }
}
