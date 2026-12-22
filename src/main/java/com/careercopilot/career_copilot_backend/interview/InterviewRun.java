package com.careercopilot.career_copilot_backend.interview;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A mock interview in progress, one per chat (id = chat session id).
 * Each scored answer is appended; finishing turns it into an InterviewSession.
 */
public record InterviewRun(String id, String title, String role, Instant startedAt, List<ScoredAnswer> answers) {

    /** @param score 1-10 from the scoring judge */
    public record ScoredAnswer(String topic, String question, String answer, int score, String feedback) {
    }

    public InterviewRun withAnswer(ScoredAnswer answer) {
        List<ScoredAnswer> next = new ArrayList<>(answers);
        next.add(answer);
        return new InterviewRun(id, title, role, startedAt, List.copyOf(next));
    }
}
