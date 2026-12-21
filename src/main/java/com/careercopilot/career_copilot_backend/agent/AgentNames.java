package com.careercopilot.career_copilot_backend.agent;

import java.util.List;

/** The names the router can pick; also the "agent" / "author" values the frontend shows. */
public final class AgentNames {

    public static final String RESUME = "resume";
    public static final String INTERVIEW = "interview";
    public static final String APPLY = "apply";
    public static final String LINKEDIN = "linkedin";
    public static final String ORCHESTRATOR = "orchestrator";

    public static final List<String> SPECIALISTS = List.of(RESUME, INTERVIEW, APPLY, LINKEDIN);

    private AgentNames() {
    }
}
