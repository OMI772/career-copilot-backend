package com.careercopilot.career_copilot_backend.interview;

import java.time.Instant;
import java.util.List;

/** One mock-interview run with its scores (0-100) per topic. */
public record InterviewSession(
        String id,
        String title,
        String role,
        Instant date,
        int overallScore,
        List<TopicScore> topics,
        List<String> weakSpots) {

    public record TopicScore(String topic, int score, int questions) {
    }
}
