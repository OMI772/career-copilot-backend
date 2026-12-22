package com.careercopilot.career_copilot_backend.storage;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Keeps documents in a map. Data is lost on restart: good for local
 * development and tests, not for production.
 *
 * Documents are stored as JSON, exactly like in DynamoDB, so both adapters
 * behave the same way (no shared mutable objects, same version checks).
 */
@Component
@ConditionalOnProperty(name = "copilot.storage.type", havingValue = "memory", matchIfMissing = true)
public class InMemoryDocumentStore implements DocumentStore {

    private final Map<String, StoredDocument> docs = new ConcurrentHashMap<>();

    @Override
    public Optional<StoredDocument> get(String userId, String type, String id) {
        return Optional.ofNullable(docs.get(key(userId, type, id)));
    }

    @Override
    public List<StoredDocument> list(String userId, String type) {
        String prefix = key(userId, type, "");
        return docs.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix))
                .map(Map.Entry::getValue)
                .sorted(Comparator.comparing(StoredDocument::id))
                .toList();
    }

    @Override
    public long put(String userId, String type, String id, String json, long expectedVersion) {
        // compute() runs atomically per key, so the version check and the write cannot interleave.
        StoredDocument written = docs.compute(key(userId, type, id), (k, current) -> {
            long currentVersion = current == null ? 0 : current.version();
            if (currentVersion != expectedVersion) {
                throw new VersionConflictException(type + " " + id + " is at version " + currentVersion
                        + ", expected " + expectedVersion);
            }
            return new StoredDocument(id, json, expectedVersion + 1);
        });
        return written.version();
    }

    @Override
    public boolean delete(String userId, String type, String id) {
        return docs.remove(key(userId, type, id)) != null;
    }

    private static String key(String userId, String type, String id) {
        return userId + "|" + type + "|" + id;
    }
}
