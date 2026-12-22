package com.careercopilot.career_copilot_backend.storage;

import com.careercopilot.career_copilot_backend.common.ApiException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base class for every repository (sessions, applications, approvals, ...).
 *
 * It turns typed records into JSON documents for the {@link DocumentStore}
 * and back, and implements the read-modify-write loop once:
 * {@link #update} reads the current version, applies the change, and writes
 * it only if nobody else wrote in between; on a clash it simply retries.
 *
 * @param <T> the record type stored, e.g. ChatSession
 */
public abstract class DocumentRepository<T> {

    private static final int MAX_ATTEMPTS = 5;

    private final DocumentStore store;
    private final JsonMapper json;
    private final String type;
    private final Class<T> recordType;
    private final Function<T, String> idOf;

    protected DocumentRepository(DocumentStore store, JsonMapper json, String type, Class<T> recordType,
                                 Function<T, String> idOf) {
        this.store = store;
        this.json = json;
        this.type = type;
        this.recordType = recordType;
        this.idOf = idOf;
    }

    /** Human name used in error messages, e.g. "Session". */
    protected abstract String label();

    public Optional<T> find(String userId, String id) {
        return store.get(userId, type, id).map(this::read);
    }

    public T get(String userId, String id) {
        return find(userId, id).orElseThrow(() -> ApiException.notFound(label() + " " + id + " not found"));
    }

    public List<T> list(String userId) {
        return store.list(userId, type).stream().map(this::read).toList();
    }

    /** Insert a new record; 409 if one with the same id exists. */
    public T create(String userId, T value) {
        try {
            store.put(userId, type, idOf.apply(value), json.writeValueAsString(value), 0);
            return value;
        } catch (VersionConflictException e) {
            throw ApiException.conflict(label() + " " + idOf.apply(value) + " already exists");
        }
    }

    /**
     * Change a record safely under concurrent writes (optimistic locking).
     * {@code change} may run more than once, so it must not have side effects
     * other than building the new value; it may throw ApiException to abort.
     */
    public T update(String userId, String id, UnaryOperator<T> change) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            StoredDocument current = store.get(userId, type, id)
                    .orElseThrow(() -> ApiException.notFound(label() + " " + id + " not found"));
            T next = change.apply(read(current));
            try {
                store.put(userId, type, id, json.writeValueAsString(next), current.version());
                return next;
            } catch (VersionConflictException e) {
                // someone else wrote first: loop, re-read, re-apply
            }
        }
        throw ApiException.conflict(label() + " " + id + " is being changed by another request; try again");
    }

    /** Insert or overwrite (used for seeding and state that has a single writer). */
    public T save(String userId, T value) {
        String id = idOf.apply(value);
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            long version = store.get(userId, type, id).map(StoredDocument::version).orElse(0L);
            try {
                store.put(userId, type, id, json.writeValueAsString(value), version);
                return value;
            } catch (VersionConflictException e) {
                // retry with the newer version
            }
        }
        throw ApiException.conflict(label() + " " + id + " is being changed by another request; try again");
    }

    public void delete(String userId, String id) {
        if (!store.delete(userId, type, id)) {
            throw ApiException.notFound(label() + " " + id + " not found");
        }
    }

    public boolean deleteIfExists(String userId, String id) {
        return store.delete(userId, type, id);
    }

    private T read(StoredDocument doc) {
        return json.readValue(doc.json(), recordType);
    }
}
