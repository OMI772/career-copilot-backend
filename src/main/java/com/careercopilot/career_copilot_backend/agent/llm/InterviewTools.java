package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.interview.InterviewRun;
import com.careercopilot.career_copilot_backend.interview.InterviewService;
import com.careercopilot.career_copilot_backend.interview.InterviewSession;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;
import java.util.stream.Collectors;

/** Tools for the mock interview: start, score each answer with the judge, finish and save. */
public class InterviewTools {

    private final AgentContext ctx;
    private final InterviewService interviews;
    private final ScoringAi judge;

    public InterviewTools(AgentContext ctx, InterviewService interviews, ScoringAi judge) {
        this.ctx = ctx;
        this.interviews = interviews;
        this.judge = judge;
    }

    @Tool(name = "load_weak_spots", value = "Topics the user scored low on in recent mock interviews.")
    public String loadWeakSpots() {
        List<String> spots = interviews.recentWeakSpots(ctx.userId());
        return spots.isEmpty() ? "No weak spots recorded yet." : "Weak spots: " + String.join("; ", spots);
    }

    @Tool(name = "interview_status", value = "Whether a mock interview is running in this chat, and the "
            + "questions answered so far with their scores.")
    public String status() {
        return interviews.active(ctx.userId(), ctx.sessionId())
                .map(run -> "Running: " + run.title() + " for " + run.role() + ". " + run.answers().size()
                        + " answer(s) scored: " + run.answers().stream()
                        .map(a -> a.topic() + " " + a.score() + "/10").collect(Collectors.joining(", ")))
                .orElse("No mock interview is running in this chat.");
    }

    @Tool(name = "start_interview", value = "Start a new mock interview in this chat. Call before the first question.")
    public String start(@P("Short title, e.g. \"Stripe onsite prep\"") String title,
                        @P("The role being practised, e.g. \"Senior Frontend Engineer\"") String role) {
        InterviewRun run = interviews.start(ctx.userId(), ctx.sessionId(), title, role);
        return "Started \"" + run.title() + "\" for " + run.role() + ".";
    }

    @Tool(name = "score_answer", value = "Score the user's answer to the question you asked, using an "
            + "independent judge. Call once per answer. Returns the score (1-10) and feedback to share.")
    public String score(@P("Topic, e.g. \"System design\" or \"Behavioral\"") String topic,
                        @P("The question you asked") String question,
                        @P("The user's answer, verbatim") String answer) {
        AnswerScore verdict = judge.score("Role: " + roleOrDefault() + "\nTopic: " + topic
                + "\nQuestion: " + question + "\nAnswer: " + answer);
        int score = Math.max(1, Math.min(10, verdict.score()));
        interviews.record(ctx.userId(), ctx.sessionId(),
                new InterviewRun.ScoredAnswer(topic, question, answer, score, verdict.feedback()));
        return "Score: " + score + "/10. Feedback: " + verdict.feedback();
    }

    @Tool(name = "finish_interview", value = "End the mock interview, save the results to the Interview page "
            + "and return the summary. Call after the last question or when the user wants to stop.")
    public String finish() {
        InterviewSession result = interviews.finish(ctx.userId(), ctx.sessionId());
        return "Saved. Overall " + result.overallScore() + "/100. Topics: " + result.topics().stream()
                .map(t -> t.topic() + " " + t.score()).collect(Collectors.joining(", "))
                + ". Weak spots: " + (result.weakSpots().isEmpty() ? "none" : String.join(", ", result.weakSpots()));
    }

    private String roleOrDefault() {
        return interviews.active(ctx.userId(), ctx.sessionId()).map(InterviewRun::role).orElse("Software Engineer");
    }
}
