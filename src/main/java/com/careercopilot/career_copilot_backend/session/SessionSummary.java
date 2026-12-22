package com.careercopilot.career_copilot_backend.session;

import java.time.Instant;

/** A chat without its messages: what GET /sessions returns for the sidebar. */
public record SessionSummary(String id, String title, Instant createdAt, Instant updatedAt, String lastAgent,
                             int messageCount) {

    public static SessionSummary of(ChatSession s) {
        return new SessionSummary(s.id(), s.title(), s.createdAt(), s.updatedAt(), s.lastAgent(),
                s.messages().size());
    }
}
