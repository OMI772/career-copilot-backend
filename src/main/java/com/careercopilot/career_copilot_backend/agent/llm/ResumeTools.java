package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;

/**
 * Tools the model may call while tailoring a resume. A new instance is made
 * for every turn, bound to that turn's user and attachments, so a tool can
 * never read another user's files.
 */
public class ResumeTools {

    private final AgentContext ctx;
    private final CandidateDocuments documents;
    private final KeywordMatcher matcher;

    public ResumeTools(AgentContext ctx, CandidateDocuments documents, KeywordMatcher matcher) {
        this.ctx = ctx;
        this.documents = documents;
        this.matcher = matcher;
    }

    @Tool(name = "read_resume", value = "Returns the full text of the user's resume: the one attached to this "
            + "message, otherwise the latest one they uploaded.")
    public String readResume() {
        return documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_RESUME)
                .map(d -> "File: " + d.filename() + "\n\n" + d.text())
                .orElse("No resume found. Ask the user to attach their resume (PDF, DOCX or TXT).");
    }

    @Tool(name = "read_job_description", value = "Returns the text of an attached or previously uploaded job "
            + "description file. If there is none, use the job description pasted in the chat.")
    public String readJobDescription() {
        return documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_JOB_DESCRIPTION)
                .map(d -> "File: " + d.filename() + "\n\n" + d.text())
                .orElse("No job description file. Use the job description from the chat, or ask for one.");
    }

    @Tool(name = "match_score", value = "Counts which must-have skills appear in the resume. Returns a score "
            + "from 0 to 100 plus the skills found and missing. Use it before and after tailoring.")
    public String matchScore(@P("Must-have skills from the job description, e.g. [\"React\", \"TypeScript\"]")
                             List<String> requiredSkills) {
        return documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_RESUME)
                .map(d -> {
                    KeywordMatcher.MatchResult r = matcher.match(d.text(), requiredSkills);
                    return "Score " + r.score() + "/100. Found: " + r.found() + ". Missing: " + r.missing() + ".";
                })
                .orElse("No resume found, so no score.");
    }
}
