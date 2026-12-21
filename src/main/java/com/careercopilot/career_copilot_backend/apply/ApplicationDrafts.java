package com.careercopilot.career_copilot_backend.apply;

import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.application.ApplicationStatus;
import com.careercopilot.career_copilot_backend.application.JobApplication;
import com.careercopilot.career_copilot_backend.common.Ids;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Prepares an application for the approval gate: tracks it as
 * "pending_approval" (so it shows on the Applications page right away) and
 * builds the preview the approval card shows. Nothing is submitted here.
 */
@Service
public class ApplicationDrafts {

    /** One screening question on the application form, with the proposed answer. */
    public record ScreeningAnswer(String question, String answer) {
    }

    /** What the agent filled in. */
    public record Draft(String company, String role, String platform, String jobUrl, String location,
                        Integer matchScore, String resumeFilename, String coverLetter,
                        List<ScreeningAnswer> answers) {
    }

    /** @param preview the approval card content (snake_case keys, as the frontend expects) */
    public record Prepared(JobApplication application, Map<String, Object> preview) {
    }

    private final ApplicationRepository applications;

    public ApplicationDrafts(ApplicationRepository applications) {
        this.applications = applications;
    }

    public Prepared prepare(String userId, Draft d) {
        JobApplication app = applications.create(userId, new JobApplication(Ids.next("app"), d.company(), d.role(),
                orDefault(d.platform(), "Company website"), ApplicationStatus.PENDING_APPROVAL.value(), null,
                Instant.now(), d.matchScore(), d.jobUrl()));

        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("company", app.company());
        preview.put("role", app.role());
        preview.put("platform", app.platform());
        preview.put("job_url", orDefault(app.jobUrl(), ""));
        preview.put("location", orDefault(d.location(), "Not specified"));
        preview.put("match_score", app.matchScore() == null ? 0 : app.matchScore());
        preview.put("resume_filename", orDefault(d.resumeFilename(), ""));
        preview.put("cover_letter", orDefault(d.coverLetter(), ""));
        preview.put("answers", (d.answers() == null ? List.<ScreeningAnswer>of() : d.answers()).stream()
                .map(a -> Map.of("question", orDefault(a.question(), ""), "answer", orDefault(a.answer(), "")))
                .toList());
        return new Prepared(app, preview);
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
