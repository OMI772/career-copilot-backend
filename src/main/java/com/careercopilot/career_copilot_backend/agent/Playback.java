package com.careercopilot.career_copilot_backend.agent;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Helpers for replies that are not written by an LLM (help text, stub agents):
 * text is streamed word by word so it feels the same as an LLM stream, and
 * tool calls are reported around real work.
 */
public final class Playback {

    private Playback() {
    }

    /** Run {@code work} as a visible tool call. */
    public static String tool(AgentEvents events, String name, Map<String, Object> args, Supplier<String> work) {
        String id = events.toolStarted(name, args);
        try {
            String result = work.get();
            events.toolFinished(id, result);
            return result;
        } catch (RuntimeException e) {
            events.toolFailed(id, e.getMessage());
            throw e;
        }
    }

    /** Stream text word by word. */
    public static void say(AgentEvents events, String text, long pauseMillis) {
        for (String piece : text.split("(?<= )")) {          // split after each space, keep the space
            events.token(piece);
            pause(pauseMillis);
        }
    }

    public static void pause(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        }
    }
}
