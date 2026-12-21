package com.careercopilot.career_copilot_backend.agent.stub;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.agent.Playback;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnStubAi;
import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.application.JobApplication;
import com.careercopilot.career_copilot_backend.apply.ApplicationDrafts;
import com.careercopilot.career_copilot_backend.apply.ApplicationDrafts.ScreeningAnswer;
import com.careercopilot.career_copilot_backend.approval.Approval;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Apply agent without an LLM. The important part is the same as the real one:
 * it prepares everything, then calls requestApproval. It never submits.
 */
@Component
@ConditionalOnStubAi
public class StubApplyAgent implements CopilotAgent {

    /** "apply to Senior Engineer at Acme" -> role "Senior Engineer", company "Acme" */
    private static final Pattern ROLE_AT_COMPANY = Pattern.compile(
            "(?:apply|applying)\\s+(?:to|for)\\s+(?:the\\s+)?(.+?)\\s+(?:role\\s+)?at\\s+([\\w&.' -]+)",
            Pattern.CASE_INSENSITIVE);

    private final ApplicationRepository applications;
    private final ApplicationDrafts drafts;

    public StubApplyAgent(ApplicationRepository applications, ApplicationDrafts drafts) {
        this.applications = applications;
        this.drafts = drafts;
    }

    @Override
    public String name() {
        return AgentNames.APPLY;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        String t = ctx.userText().toLowerCase(Locale.ROOT);
        if (t.contains("my applications") || t.contains("status") || t.contains("track")) {
            listApplications(ctx, events);
        } else {
            prepareApplication(ctx, events);
        }
    }

    private void listApplications(AgentContext ctx, AgentEvents events) {
        List<JobApplication> apps = applications.listNewestFirst(ctx.userId());
        Playback.tool(events, "list_applications", Map.of(), () -> apps.size() + " applications");
        String rows = apps.stream()
                .map(a -> "| " + a.company() + " | " + a.role() + " | " + a.status() + " |")
                .collect(Collectors.joining("\n"));
        Playback.say(events, apps.isEmpty() ? "You have no tracked applications yet."
                : "Here's where things stand:\n\n| Company | Role | Status |\n|---|---|---|\n" + rows
                        + "\n\nFull details are on the [Applications](/applications) page.", 10);
    }

    private void prepareApplication(AgentContext ctx, AgentEvents events) {
        Matcher m = ROLE_AT_COMPANY.matcher(ctx.userText());
        boolean named = m.find();
        String role = named ? m.group(1).trim() : "Senior Frontend Engineer, Platform";
        String company = named ? m.group(2).trim().replaceAll("[.!?]+$", "") : "Acme";

        Playback.tool(events, "prepare_application", Map.of("company", company, "role", role), () -> "7 fields filled");
        ApplicationDrafts.Prepared prepared = drafts.prepare(ctx.userId(), new ApplicationDrafts.Draft(company, role,
                "Greenhouse", "", "Remote", 80, "resume.pdf",
                "Hi " + company + " team,\n\nI'm applying for the " + role + " role. "
                        + "(Scripted cover letter: an LLM provider writes a real one.)\n\nBest regards",
                List.of(new ScreeningAnswer("Are you authorized to work in this location?", "Yes"),
                        new ScreeningAnswer("Notice period", "1 month"))));

        Playback.say(events, "Your application to **" + company + "** is ready. Check the cover letter and "
                + "answers below. **Nothing gets submitted until you approve.**", 15);
        events.requestApproval(Approval.KIND_APPLY, prepared.preview(), prepared.application().id());
    }
}
