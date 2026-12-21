package com.careercopilot.career_copilot_backend.session;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Chats of one user. Storage (memory or DynamoDB) is decided by DocumentStore. */
@Repository
public class SessionRepository extends DocumentRepository<ChatSession> {

    public SessionRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "SESSION", ChatSession.class, ChatSession::id);
    }

    @Override
    protected String label() {
        return "Session";
    }

    public List<ChatSession> listNewestFirst(String userId) {
        return list(userId).stream()
                .sorted(Comparator.comparing(ChatSession::updatedAt).reversed())
                .toList();
    }
}
