package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import com.careercopilot.career_copilot_backend.interview.InterviewService;
import com.careercopilot.career_copilot_backend.linkedin.Guardrails;
import com.careercopilot.career_copilot_backend.linkedin.LinkedInDrafts;
import org.springframework.stereotype.Component;

/** Turns what the user learned into a LinkedIn post plus a short PDF, then asks for approval. */
@Component
@ConditionalOnLlm
public class LinkedInAgent implements CopilotAgent {

    private final LlmAgentRunner runner;
    private final Guardrails guardrails;
    private final LinkedInDrafts drafts;
    private final InterviewService interviews;

    public LinkedInAgent(LlmAgentRunner runner, Guardrails guardrails, LinkedInDrafts drafts,
                         InterviewService interviews) {
        this.runner = runner;
        this.guardrails = guardrails;
        this.drafts = drafts;
        this.interviews = interviews;
    }

    @Override
    public String name() {
        return AgentNames.LINKEDIN;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        runner.run("linkedin", ctx, events, new LinkedInTools(ctx, events, guardrails, drafts, interviews));
    }
}
