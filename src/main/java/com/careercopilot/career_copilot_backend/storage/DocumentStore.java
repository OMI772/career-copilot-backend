package com.careercopilot.career_copilot_backend.storage;

import java.util.List;
import java.util.Optional;

/**
 * The storage "port": the only thing repositories know about the database.
 * Two adapters implement it:
 *
 *   InMemoryDocumentStore  (copilot.storage.type=memory, the default)
 *   DynamoDbDocumentStore  (copilot.storage.type=dynamodb)
 *
 * Every document lives under (userId, type, id), so data is always scoped to
 * one user. Documents are JSON strings; repositories do the (de)serialization.
 */
public interface DocumentStore {

    Optional<StoredDocument> get(String userId, String type, String id);

    List<StoredDocument> list(String userId, String type);

    /**
     * Write a document with optimistic locking.
     *
     * @param expectedVersion 0 = the document must not exist yet; otherwise the
     *                        stored version must still equal this number
     * @return the new version (expectedVersion + 1)
     * @throws VersionConflictException if the version check fails
     */
    long put(String userId, String type, String id, String json, long expectedVersion);

    /** @return false if there was nothing to delete */
    boolean delete(String userId, String type, String id);
}
