package com.careercopilot.career_copilot_backend.agent.routing;

/**
 * The router's answer: which agent handles the message, and why (shown in the UI).
 *
 * @param agent "resume" | "interview" | "apply" | "linkedin", or "none" / null for the help reply
 */
public record RouteDecision(String agent, String reason) {

    public static RouteDecision none() {
        return new RouteDecision(null, "");
    }

    public boolean hasAgent() {
        return agent != null && !agent.isBlank() && !"none".equals(agent);
    }
}
