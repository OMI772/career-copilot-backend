package com.careercopilot.career_copilot_backend.common;

/**
 * The error body the frontend expects: {"detail": "Session ses_1 not found"}.
 * (That is FastAPI's format; the frontend reads the "detail" field.)
 */
public record ErrorResponse(String detail) {
}
