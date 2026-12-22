package com.careercopilot.career_copilot_backend.session;

/** Why the orchestrator picked an agent; shown as a small banner in the chat. */
public record Routing(String agent, String reason) {
}
