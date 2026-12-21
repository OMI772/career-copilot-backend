package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import org.springframework.stereotype.Component;

/** Reads the resume and job description, scores the match and rewrites bullets. */
@Component
@ConditionalOnLlm
public class ResumeAgent implements CopilotAgent {

    private final LlmAgentRunner runner;
    private final CandidateDocuments documents;
    private final KeywordMatcher matcher;

    public ResumeAgent(LlmAgentRunner runner, CandidateDocuments documents, KeywordMatcher matcher) {
        this.runner = runner;
        this.documents = documents;
        this.matcher = matcher;
    }

    @Override
    public String name() {
        return AgentNames.RESUME;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        runner.run("resume", ctx, events, new ResumeTools(ctx, documents, matcher));
    }
}
