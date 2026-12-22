package com.careercopilot.career_copilot_backend.common;

import org.springframework.http.HttpStatus;

/**
 * Throw this anywhere in the code to send a clean HTTP error to the client,
 * e.g. {@code throw ApiException.notFound("Session ses_1 not found")}.
 * GlobalExceptionHandler turns it into {"detail": "..."} with the right status.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String detail) {
        super(detail);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, detail);
    }

    public static ApiException conflict(String detail) {
        return new ApiException(HttpStatus.CONFLICT, detail);
    }

    public static ApiException badRequest(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, detail);
    }
}
