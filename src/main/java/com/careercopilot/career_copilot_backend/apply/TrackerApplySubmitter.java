package com.careercopilot.career_copilot_backend.apply;

import com.careercopilot.career_copilot_backend.application.JobApplication;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * The honest default: we cannot press "Submit" on a job board for the user,
 * so we hand them the approved cover letter and answers and the link, and
 * track the application as submitted.
 */
@Component
public class TrackerApplySubmitter implements ApplySubmitter {

    @Override
    public Submission submit(String userId, JobApplication application, Map<String, Object> approvedPreview) {
        String where = application.jobUrl() == null || application.jobUrl().isBlank()
                ? "the " + application.platform() + " posting"
                : "[the posting](" + application.jobUrl() + ")";
        return new Submission("manual", "Open " + where + " and paste the approved cover letter and answers; "
                + application.platform() + " has no public API that lets me submit for you.");
    }
}
