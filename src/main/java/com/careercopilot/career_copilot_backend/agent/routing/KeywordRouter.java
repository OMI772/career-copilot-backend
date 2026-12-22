package com.careercopilot.career_copilot_backend.agent.routing;

import com.careercopilot.career_copilot_backend.agent.AgentNames;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Routing by keywords. Fast, free, predictable; the fallback when no LLM is available. */
@Component
public class KeywordRouter implements Router {

    @Override
    public RouteDecision route(String text, boolean hasAttachments, String lastAgent) {
        String t = text.toLowerCase(Locale.ROOT);
        if (containsAny(t, "linkedin", "post about", "share my learning")) {
            return new RouteDecision(AgentNames.LINKEDIN, "User wants to share learnings: LinkedIn agent drafts post + PDF.");
        }
        if (containsAny(t, "my applications", "application status", "track")) {
            return new RouteDecision(AgentNames.APPLY, "User asked about tracked applications: apply agent owns tracking.");
        }
        if (containsAny(t, "apply", "submit")) {
            return new RouteDecision(AgentNames.APPLY, "User wants to apply to a role: apply agent prepares the application.");
        }
        if (containsAny(t, "interview", "mock", "practice", "practise", "quiz")) {
            return new RouteDecision(AgentNames.INTERVIEW, "User wants to practise: interview prep agent runs the quiz.");
        }
        if (hasAttachments || containsAny(t, "resume", "cv", "job description", "tailor")) {
            return new RouteDecision(AgentNames.RESUME, "Request mentions a resume or job description: resume agent tailors it.");
        }
        if (lastAgent != null && AgentNames.SPECIALISTS.contains(lastAgent)) {
            return new RouteDecision(lastAgent, "Follow-up in an ongoing conversation: staying with the " + lastAgent + " agent.");
        }
        return RouteDecision.none();
    }

    private static boolean containsAny(String text, String... words) {
        for (String w : words) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }
}
