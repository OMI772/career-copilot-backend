package com.careercopilot.career_copilot_backend.agent.routing;

/**
 * Picks the agent for a message. Two strategies:
 * KeywordRouter (rules, always available) and LlmRouter (asks the model,
 * falls back to the keyword rules if the model fails).
 */
public interface Router {

    /** @param lastAgent the agent that answered the previous message, so follow-ups stay with it */
    RouteDecision route(String text, boolean hasAttachments, String lastAgent);
}
