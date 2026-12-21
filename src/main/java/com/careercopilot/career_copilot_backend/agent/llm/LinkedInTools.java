package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.interview.InterviewService;
import com.careercopilot.career_copilot_backend.linkedin.Guardrails;
import com.careercopilot.career_copilot_backend.linkedin.LearningPdfGenerator.Section;
import com.careercopilot.career_copilot_backend.linkedin.LinkedInDrafts;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.List;
import java.util.stream.Collectors;

/** Tools for the LinkedIn agent. Like Apply, it can only prepare a post for approval, never publish it. */
public class LinkedInTools {

    private final AgentContext ctx;
    private final AgentEvents events;
    private final Guardrails guardrails;
    private final LinkedInDrafts drafts;
    private final InterviewService interviews;

    public LinkedInTools(AgentContext ctx, AgentEvents events, Guardrails guardrails, LinkedInDrafts drafts,
                         InterviewService interviews) {
        this.ctx = ctx;
        this.events = events;
        this.guardrails = guardrails;
        this.drafts = drafts;
        this.interviews = interviews;
    }

    @Tool(name = "recent_learning_topics", value = "Topics the user practised recently in mock interviews; "
            + "useful material for a learning post.")
    public String recentTopics() {
        List<String> spots = interviews.recentWeakSpots(ctx.userId());
        return spots.isEmpty() ? "No recent interview topics." : "Recently practised: " + String.join(", ", spots);
    }

    @Tool(name = "check_guardrails", value = "Check a draft post for confidential data, unsupported claims, tone "
            + "and length. Returns pass / warn / fail per check.")
    public String check(@P("The post text") String postText, @P("Hashtags, e.g. [\"#webdev\"]") List<String> hashtags) {
        return format(guardrails.check(postText, hashtags));
    }

    @Tool(name = "prepare_linkedin_post", value = "Build the learning PDF and show the user an approval card for "
            + "the post. This does NOT publish anything. If a guardrail fails, nothing is shown: fix the text and "
            + "call again.")
    public String prepare(@P("The post text, first person, under 1300 characters") String postText,
                          @P("3 to 5 hashtags") List<String> hashtags,
                          @P("Title of the learning PDF") String pdfTitle,
                          @P("PDF sections: a heading and a paragraph each, 2 to 5 sections") List<Section> sections) {
        if (events.approvalRequested()) {
            return "An approval card is already shown in this turn. Do not call prepare_linkedin_post again.";
        }
        LinkedInDrafts.Draft draft = drafts.prepare(ctx.userId(), postText, hashtags, pdfTitle, sections);
        if (!draft.ready()) {
            return "Blocked by guardrails, nothing shown to the user. Fix these and call again:\n"
                    + format(draft.guardrails());
        }
        events.requestApproval(Approval.KIND_LINKEDIN, draft.preview(), null);
        return "Approval card shown with a " + draft.preview().get("pdf_pages") + "-page PDF. Nothing is posted "
                + "until the user approves.";
    }

    private static String format(List<Guardrails.Result> results) {
        return results.stream().map(r -> r.check() + ": " + r.status() + " (" + r.detail() + ")")
                .collect(Collectors.joining("\n"));
    }
}
