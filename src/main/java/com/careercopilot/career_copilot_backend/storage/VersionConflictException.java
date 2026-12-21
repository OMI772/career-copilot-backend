package com.careercopilot.career_copilot_backend.storage;

/** Someone else wrote the document since we read it; read again and retry. */
public class VersionConflictException extends RuntimeException {

    public VersionConflictException(String message) {
        super(message);
    }
}
