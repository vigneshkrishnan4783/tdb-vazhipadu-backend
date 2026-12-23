package com.tdb.vazhipadu.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.tdb.vazhipadu.common.api.ApiErrorResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

    @Test
    void mapsDataIntegrityViolationToConflictWithConsistentErrorEnvelope() {
        Instant fixedNow = Instant.parse("2026-12-23T06:00:00Z");
        GlobalExceptionHandler handler = new GlobalExceptionHandler(Clock.fixed(fixedNow, ZoneOffset.UTC));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/temples/1/offerings");

        ResponseEntity<ApiErrorResponse> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("unique constraint uq_offerings_temple_normalized_name"),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(409);
        assertThat(response.getBody().code()).isEqualTo("DATA_CONFLICT");
        assertThat(response.getBody().path()).isEqualTo("/api/v1/temples/1/offerings");
        assertThat(response.getBody().timestamp()).isEqualTo(fixedNow);
        assertThat(response.getBody().message()).doesNotContain("uq_offerings_temple_normalized_name");
    }
}
