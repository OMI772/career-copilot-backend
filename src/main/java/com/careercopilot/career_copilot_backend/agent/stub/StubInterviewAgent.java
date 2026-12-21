package com.careercopilot.career_copilot_backend.agent.stub;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.agent.Playback;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnStubAi;
import com.careercopilot.career_copilot_backend.interview.InterviewRun;
import com.careercopilot.career_copilot_backend.interview.InterviewService;
import com.careercopilot.career_copilot_backend.interview.InterviewSession;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Mock interview without an LLM: three fixed questions, a simple length-based
 * score, and a real saved result on the Interview page at the end.
 */
@Component
@ConditionalOnStubAi
public class StubInterviewAgent implements CopilotAgent {

    record Question(String topic, String text) {
    }

    static final List<Question> QUESTIONS = List.of(
            new Question("System design", "Design the caching layer for a dashboard that shows live data. "
                    + "How do you keep it fresh without overloading the API?"),
            new Question("Behavioral", "Tell me about a time you disagreed with a technical decision. "
                    + "What did you do, and what happened?"),
            new Question("Coding", "How would you find the first repeated character in a string, "
                    + "and what is the time complexity?"));

    private final InterviewService interviews;

    public StubInterviewAgent(InterviewService interviews) {
        this.interviews = interviews;
    }

    @Override
    public String name() {
        return AgentNames.INTERVIEW;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        Optional<InterviewRun> run = interviews.active(ctx.userId(), ctx.sessionId());
        if (run.isEmpty() || wantsNewInterview(ctx.userText())) {
            start(ctx, events);
        } else {
            answer(ctx, events, run.get());
        }
    }

    private void start(AgentContext ctx, AgentEvents events) {
        Playback.tool(events, "load_weak_spots", Map.of(), () -> {
            List<String> spots = interviews.recentWeakSpots(ctx.userId());
            return spots.isEmpty() ? "none yet" : String.join(", ", spots);
        });
        Playback.tool(events, "start_interview", Map.of("questions", QUESTIONS.size()), () -> {
            interviews.start(ctx.userId(), ctx.sessionId(), "Mock interview", "Software Engineer");
            return "Started";
        });
        Question q = QUESTIONS.getFirst();
        Playback.say(events, "Let's go. I'll ask " + QUESTIONS.size() + " questions and score each from 1 to 10.\n\n"
                + "**Question 1 of " + QUESTIONS.size() + " (" + q.topic() + ")**\n\n" + q.text(), 15);
    }

    private void answer(AgentContext ctx, AgentEvents events, InterviewRun run) {
        int index = run.answers().size();
        Question asked = QUESTIONS.get(Math.min(index, QUESTIONS.size() - 1));
        int score = scoreByEffort(ctx.userText());
        String feedback = score >= 8 ? "Clear and detailed." : "Add a concrete example and a number to make it stronger.";
        Playback.tool(events, "score_answer", Map.of("topic", asked.topic()), () -> {
            interviews.record(ctx.userId(), ctx.sessionId(),
                    new InterviewRun.ScoredAnswer(asked.topic(), asked.text(), ctx.userText(), score, feedback));
            return score + " / 10";
        });

        StringBuilder reply = new StringBuilder("**Score: " + score + "/10.** " + feedback + "\n\n");
        if (index + 1 < QUESTIONS.size()) {
            Question next = QUESTIONS.get(index + 1);
            reply.append("**Question ").append(index + 2).append(" of ").append(QUESTIONS.size()).append(" (")
                    .append(next.topic()).append(")**\n\n").append(next.text());
        } else {
            InterviewSession result = interviews.finish(ctx.userId(), ctx.sessionId());
            Playback.tool(events, "finish_interview", Map.of(), () -> "Overall " + result.overallScore() + "/100");
            reply.append("That's the last one. Overall: **").append(result.overallScore())
                    .append("/100**. Your results are on the [Interview](/interview) page.");
        }
        Playback.say(events, reply.toString(), 15);
    }

    /** Stand-in for the LLM judge: longer, more specific answers score higher. */
    static int scoreByEffort(String answer) {
        String a = answer == null ? "" : answer;
        int score = 4 + Math.min(4, a.split("\\s+").length / 15);
        if (a.matches(".*\\d.*")) {
            score++;                                         // mentions a number
        }
        if (a.toLowerCase(Locale.ROOT).contains("because")) {
            score++;                                         // explains a reason
        }
        return Math.min(10, score);
    }

    private static boolean wantsNewInterview(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        return t.contains("start") || t.contains("new interview") || t.contains("mock interview");
    }
}
