package com.tdb.vazhipadu.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * Consistent JSON error envelope returned for all API error responses.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors
) {

    public record FieldErrorDetail(String field, String message) {
    }

    public static ApiErrorResponse of(Instant timestamp, int status, String code, String message, String path) {
        return new ApiErrorResponse(timestamp, status, code, message, path, List.of());
    }

    public static ApiErrorResponse ofValidation(
            Instant timestamp,
            int status,
            String code,
            String message,
            String path,
            List<FieldErrorDetail> fieldErrors
    ) {
        return new ApiErrorResponse(timestamp, status, code, message, path, List.copyOf(fieldErrors));
    }
}
