package com.careercopilot.career_copilot_backend.interview;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.interview.InterviewRun.ScoredAnswer;
import com.careercopilot.career_copilot_backend.interview.InterviewSession.TopicScore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Mock interview use cases: start, record a scored answer, finish.
 * The Interview agent's tools call these; the LLM decides when.
 */
@Service
public class InterviewService {

    /** A topic averaging below this (out of 10) becomes a weak spot. */
    private static final double WEAK_SPOT_BELOW = 7.0;

    private final InterviewRunRepository runs;
    private final InterviewRepository history;

    public InterviewService(InterviewRunRepository runs, InterviewRepository history) {
        this.runs = runs;
        this.history = history;
    }

    /** Start (or restart) the mock interview of one chat. */
    public InterviewRun start(String userId, String chatId, String title, String role) {
        InterviewRun run = new InterviewRun(chatId, blankTo(title, "Mock interview"),
                blankTo(role, "Software Engineer"), Instant.now(), List.of());
        return runs.save(userId, run);
    }

    public Optional<InterviewRun> active(String userId, String chatId) {
        return runs.find(userId, chatId);
    }

    public InterviewRun record(String userId, String chatId, ScoredAnswer answer) {
        if (runs.find(userId, chatId).isEmpty()) {
            start(userId, chatId, null, null);
        }
        return runs.update(userId, chatId, run -> run.withAnswer(answer));
    }

    /** Turn the run into a scored InterviewSession (0-100 per topic) and close it. */
    public InterviewSession finish(String userId, String chatId) {
        InterviewRun run = runs.find(userId, chatId)
                .orElseThrow(() -> ApiException.badRequest("No mock interview is running in this chat"));
        if (run.answers().isEmpty()) {
            throw ApiException.badRequest("No answers were scored yet");
        }
        Map<String, List<ScoredAnswer>> byTopic = run.answers().stream()
                .collect(Collectors.groupingBy(ScoredAnswer::topic, LinkedHashMap::new, Collectors.toList()));

        List<TopicScore> topics = new ArrayList<>();
        List<String> weakSpots = new ArrayList<>();
        byTopic.forEach((topic, answers) -> {
            double avg = answers.stream().mapToInt(ScoredAnswer::score).average().orElse(0);
            topics.add(new TopicScore(topic, (int) Math.round(avg * 10), answers.size()));
            if (avg < WEAK_SPOT_BELOW) {
                weakSpots.add(topic);
            }
        });
        double overallAvg = run.answers().stream().mapToInt(ScoredAnswer::score).average().orElse(0);

        InterviewSession result = new InterviewSession(Ids.next("int"), run.title(), run.role(), Instant.now(),
                (int) Math.round(overallAvg * 10), List.copyOf(topics), List.copyOf(weakSpots));
        history.create(userId, result);
        runs.deleteIfExists(userId, chatId);
        return result;
    }

    /** Weak spots from the last three interviews, for the agent to focus on. */
    public List<String> recentWeakSpots(String userId) {
        return history.listNewestFirst(userId).stream()
                .limit(3)
                .flatMap(s -> s.weakSpots().stream())
                .distinct()
                .toList();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
