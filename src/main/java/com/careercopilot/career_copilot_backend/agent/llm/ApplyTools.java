package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.apply.ApplicationDrafts;
import com.careercopilot.career_copilot_backend.apply.ApplicationDrafts.ScreeningAnswer;
import com.careercopilot.career_copilot_backend.apply.JobPostingFetcher;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tools for the Apply agent. Note what is NOT here: a "submit" tool. The model
 * can only prepare an application and ask for approval; submitting happens in
 * ApplyApprovalHandler after the user clicks Approve.
 */
public class ApplyTools {

    private final AgentContext ctx;
    private final AgentEvents events;
    private final ApplicationRepository applications;
    private final ApplicationDrafts drafts;
    private final JobPostingFetcher fetcher;
    private final CandidateDocuments documents;
    private final KeywordMatcher matcher;

    public ApplyTools(AgentContext ctx, AgentEvents events, ApplicationRepository applications,
                      ApplicationDrafts drafts, JobPostingFetcher fetcher, CandidateDocuments documents,
                      KeywordMatcher matcher) {
        this.ctx = ctx;
        this.events = events;
        this.applications = applications;
        this.drafts = drafts;
        this.fetcher = fetcher;
        this.documents = documents;
        this.matcher = matcher;
    }

    @Tool(name = "list_applications", value = "The user's tracked job applications, newest first.")
    public String listApplications() {
        var apps = applications.listNewestFirst(ctx.userId());
        if (apps.isEmpty()) {
            return "No applications tracked yet.";
        }
        return apps.stream()
                .map(a -> "- " + a.company() + " | " + a.role() + " | " + a.status() + " | match " + a.matchScore())
                .collect(Collectors.joining("\n"));
    }

    @Tool(name = "fetch_job_posting", value = "Download a public job posting page and return its text.")
    public String fetchJobPosting(@P("The posting's http(s) URL") String url) {
        try {
            return fetcher.fetch(url);
        } catch (IllegalArgumentException e) {
            return "Cannot fetch that URL: " + e.getMessage();
        }
    }

    @Tool(name = "read_resume", value = "The text of the user's resume (attached, or latest uploaded).")
    public String readResume() {
        return documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_RESUME)
                .map(d -> "File: " + d.filename() + "\n\n" + d.text())
                .orElse("No resume uploaded. Ask the user to attach one.");
    }

    @Tool(name = "match_score", value = "Score 0-100: which must-have skills of the job appear in the resume.")
    public String matchScore(@P("Must-have skills from the posting") List<String> requiredSkills) {
        return documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_RESUME)
                .map(d -> {
                    KeywordMatcher.MatchResult r = matcher.match(d.text(), requiredSkills);
                    return "Score " + r.score() + ". Found: " + r.found() + ". Missing: " + r.missing() + ".";
                })
                .orElse("No resume uploaded, so no score.");
    }

    @Tool(name = "prepare_application", value = "Prepare the application and show the user an approval card. "
            + "This does NOT submit anything; it is submitted only if the user approves. Call it once, last.")
    public String prepareApplication(
            @P("Company name") String company,
            @P("Job title") String role,
            @P("Where the job is posted, e.g. Greenhouse, Lever, Workday, LinkedIn") String platform,
            @P("Posting URL, or empty") String jobUrl,
            @P("Location, e.g. \"Remote (EU)\"") String location,
            @P("Match score 0-100 from match_score") int matchScore,
            @P("File name of the resume to send") String resumeFilename,
            @P("The full cover letter") String coverLetter,
            @P("Screening questions with proposed answers") List<ScreeningAnswer> answers) {
        if (events.approvalRequested()) {
            return "An approval card is already shown in this turn. Do not call prepare_application again.";
        }
        ApplicationDrafts.Prepared prepared = drafts.prepare(ctx.userId(), new ApplicationDrafts.Draft(company, role,
                platform, jobUrl, location, matchScore, resumeFilename, coverLetter, answers));
        events.requestApproval(Approval.KIND_APPLY, prepared.preview(), prepared.application().id());
        return "Approval card shown. Tell the user to review it; nothing is submitted until they approve.";
    }
}
