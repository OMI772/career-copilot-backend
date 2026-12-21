package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.apply.ApplicationDrafts;
import com.careercopilot.career_copilot_backend.apply.JobPostingFetcher;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import org.springframework.stereotype.Component;

/** Reads a posting, scores the fit, writes the cover letter and answers, then asks for approval. */
@Component
@ConditionalOnLlm
public class ApplyAgent implements CopilotAgent {

    private final LlmAgentRunner runner;
    private final ApplicationRepository applications;
    private final ApplicationDrafts drafts;
    private final JobPostingFetcher fetcher;
    private final CandidateDocuments documents;
    private final KeywordMatcher matcher;

    public ApplyAgent(LlmAgentRunner runner, ApplicationRepository applications, ApplicationDrafts drafts,
                      JobPostingFetcher fetcher, CandidateDocuments documents, KeywordMatcher matcher) {
        this.runner = runner;
        this.applications = applications;
        this.drafts = drafts;
        this.fetcher = fetcher;
        this.documents = documents;
        this.matcher = matcher;
    }

    @Override
    public String name() {
        return AgentNames.APPLY;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        runner.run("apply", ctx, events,
                new ApplyTools(ctx, events, applications, drafts, fetcher, documents, matcher));
    }
}
