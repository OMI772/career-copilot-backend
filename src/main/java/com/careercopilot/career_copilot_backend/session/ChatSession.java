package com.careercopilot.career_copilot_backend.session;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * A chat conversation with all its messages: what GET /sessions/{id} returns.
 *
 * It is an immutable record. "Changing" a chat means building a new copy
 * (withMessage, withTitle, ...) and saving it through SessionRepository.update,
 * which guards against two requests overwriting each other.
 */
public record ChatSession(
        String id,
        String title,
        Instant createdAt,
        Instant updatedAt,
        String lastAgent,
        List<ChatMessage> messages) {

    public static final String DEFAULT_TITLE = "New chat";

    public static ChatSession start(String id, String title) {
        Instant now = Instant.now();
        String t = (title == null || title.isBlank()) ? DEFAULT_TITLE : title.trim();
        return new ChatSession(id, t, now, now, null, List.of());
    }

    public ChatSession withMessage(ChatMessage message) {
        List<ChatMessage> next = new ArrayList<>(messages);
        next.add(message);
        String agent = message.agent() != null ? message.agent() : lastAgent;
        return new ChatSession(id, title, createdAt, Instant.now(), agent, List.copyOf(next));
    }

    /** Replace one message (by id) with a changed copy; unknown ids leave the chat as it is. */
    public ChatSession withMessageChanged(String messageId, UnaryOperator<ChatMessage> change) {
        List<ChatMessage> next = messages.stream()
                .map(m -> m.id().equals(messageId) ? change.apply(m) : m)
                .toList();
        return new ChatSession(id, title, createdAt, Instant.now(), lastAgent, next);
    }

    public ChatSession withTitle(String newTitle) {
        return new ChatSession(id, newTitle, createdAt, updatedAt, lastAgent, messages);
    }

    /** The first message names the chat, like most chat apps do. */
    public ChatSession withTitleFromFirstMessage(String text) {
        if (!DEFAULT_TITLE.equals(title) || text == null || text.isBlank()) {
            return this;
        }
        String t = text.strip().replaceAll("\\s+", " ");
        return withTitle(t.length() > 48 ? t.substring(0, 48) : t);
    }
}
