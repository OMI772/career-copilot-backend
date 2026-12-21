package com.careercopilot.career_copilot_backend.agent.stub;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.agent.Playback;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnStubAi;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments;
import com.careercopilot.career_copilot_backend.resume.CandidateDocuments.NamedText;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Resume agent without an LLM: it really reads the files and really counts
 * skills (the same tools the LLM agent uses), but the advice is a template.
 */
@Component
@ConditionalOnStubAi
public class StubResumeAgent implements CopilotAgent {

    /** Skills the stub looks for in a job description. The LLM agent extracts them itself. */
    static final List<String> COMMON_SKILLS = List.of("Java", "Spring Boot", "Python", "JavaScript", "TypeScript",
            "React", "Node.js", "Go", "Kotlin", "SQL", "PostgreSQL", "DynamoDB", "AWS", "Docker", "Kubernetes",
            "Terraform", "GraphQL", "REST", "CI/CD", "Kafka", "Redis", "System design", "Testing", "Accessibility");

    private final CandidateDocuments documents;
    private final KeywordMatcher matcher;

    public StubResumeAgent(CandidateDocuments documents, KeywordMatcher matcher) {
        this.documents = documents;
        this.matcher = matcher;
    }

    @Override
    public String name() {
        return AgentNames.RESUME;
    }

    @Override
    public void run(AgentContext ctx, AgentEvents events) {
        Optional<NamedText> resume = documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_RESUME);
        Playback.tool(events, "read_resume", Map.of(), () -> resume
                .map(r -> "Read " + r.filename() + " (" + r.text().length() + " characters)")
                .orElse("No resume uploaded"));
        if (resume.isEmpty()) {
            Playback.say(events, "Attach your resume (PDF, DOCX or TXT) and a job description, and I'll "
                    + "check how well they match.", 15);
            return;
        }

        String jdText = documents.find(ctx.userId(), ctx.attachments(), CandidateDocuments.KIND_JOB_DESCRIPTION)
                .map(NamedText::text).orElse(ctx.userText());
        List<String> required = skillsIn(jdText);
        Playback.tool(events, "parse_job_description", Map.of("source", "jd"),
                () -> required.size() + " known skills found");
        KeywordMatcher.MatchResult match = matcher.match(resume.get().text(), required);
        Playback.tool(events, "match_score", Map.of("required_skills", required),
                () -> match.score() + " / 100");

        String reply = required.isEmpty()
                ? "I read **" + resume.get().filename() + "**, but found no skills to compare against. "
                        + "Attach the job description (kind \"jd\") or paste it in the chat."
                : """
                  I compared **%s** with the job description. Match score: **%d/100**.

                  - Found: %s
                  - Missing: %s

                  Add the missing skills you really have, near the top, with a measurable result each.

                  _(Scripted reply: set AI_PROVIDER to gemini, anthropic or bedrock for real tailoring.)_"""
                        .formatted(resume.get().filename(), match.score(), list(match.found()), list(match.missing()));
        Playback.say(events, reply, 15);
    }

    static List<String> skillsIn(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        return COMMON_SKILLS.stream().filter(s -> t.contains(s.toLowerCase(Locale.ROOT))).toList();
    }

    private static String list(List<String> items) {
        return items.isEmpty() ? "none" : String.join(", ", items);
    }
}
