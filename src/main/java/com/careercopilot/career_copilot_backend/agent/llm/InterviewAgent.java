package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import com.careercopilot.career_copilot_backend.interview.InterviewService;
import org.springframework.stereotype.Component;

/** Runs a mock interview: asks questions, has the judge score each answer, saves the result. */
@Component
@ConditionalOnLlm
public class InterviewAgent implements CopilotAgent {

    private final LlmAgentRunner runner;
    private final InterviewService interviews;
    private final ScoringAi judge;

    public InterviewAgent(LlmAgentRunner runner, InterviewService interviews, ScoringAi judge) {
        this.runner = runner;
        this.interviews = interviews;
        this.judge = judge;
    }

    @Override
    public String name() {
        return AgentNames.INTERVIEW;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        runner.run("interview", ctx, events, new InterviewTools(ctx, interviews, judge));
    }
}
