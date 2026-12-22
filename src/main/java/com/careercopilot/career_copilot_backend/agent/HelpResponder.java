package com.careercopilot.career_copilot_backend.agent;

import org.springframework.stereotype.Component;

/** What the orchestrator says itself when no specialist fits. No LLM call: it is the same every time. */
@Component
public class HelpResponder {

    static final String HELP = """
            I can help with four things:

            - **Resume**: attach your resume and a job description, and I'll tailor it.
            - **Interview prep**: say "start a mock interview" and I'll quiz and score you.
            - **Apply**: say "apply to <role> at <company>" and I'll prepare it for your approval.
            - **LinkedIn**: say "draft a LinkedIn post about what I learned" and I'll write one.

            What would you like to do?""";

    public void run(AgentContext context, AgentEvents events) {
        Playback.say(events, HELP, 10);
    }
}
