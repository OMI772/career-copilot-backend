package com.careercopilot.career_copilot_backend.storage;

/**
 * One stored object as JSON plus its version number.
 * The version goes up by one on every write (optimistic locking).
 */
public record StoredDocument(String id, String json, long version) {
}
