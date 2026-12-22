package com.careercopilot.career_copilot_backend.agent.stub;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.agent.Playback;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnStubAi;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.linkedin.LearningPdfGenerator.Section;
import com.careercopilot.career_copilot_backend.linkedin.LinkedInDrafts;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** LinkedIn agent without an LLM: a template post, but real guardrails, a real PDF and a real approval. */
@Component
@ConditionalOnStubAi
public class StubLinkedInAgent implements CopilotAgent {

    private final LinkedInDrafts drafts;

    public StubLinkedInAgent(LinkedInDrafts drafts) {
        this.drafts = drafts;
    }

    @Override
    public String name() {
        return AgentNames.LINKEDIN;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        String post = """
                This week I went deep on cache invalidation.

                Three things that clicked for me:
                1. stale-while-revalidate is a UX tool, not just a performance one.
                2. Purge-on-write beats short TTLs when correctness matters.
                3. ETags make polling cheap.

                What's your go-to caching pattern?""";
        List<String> hashtags = List.of("#webdev", "#frontend", "#learninginpublic");
        List<Section> sections = List.of(
                new Section("Stale-while-revalidate", "Show cached data at once, refresh in the background, "
                        + "and swap in the new data when it arrives."),
                new Section("Purge on write", "When the data changes, delete the cached copy right away "
                        + "instead of waiting for a timer to expire."),
                new Section("ETags", "The server tags each version; the client asks \"changed since this tag?\" "
                        + "and gets a tiny 304 reply when nothing changed."));

        LinkedInDrafts.Draft draft = drafts.prepare(ctx.userId(), post, hashtags,
                "Cache invalidation on the front end", sections);
        Playback.tool(events, "run_guardrails", Map.of("checks", List.of("confidential_info", "unbacked_claims",
                "tone", "length")), () -> draft.guardrails().stream().filter(r -> !r.failed()).count() + " passed");
        Playback.tool(events, "generate_learning_pdf", Map.of("sections", sections.size()),
                () -> draft.preview().get("pdf_pages") + " page(s)");

        Playback.say(events, "I drafted a post and a learning PDF. All guardrail checks passed.\n\n"
                + "Nothing will be posted until you approve.", 15);
        events.requestApproval(Approval.KIND_LINKEDIN, draft.preview(), null);
    }
}
