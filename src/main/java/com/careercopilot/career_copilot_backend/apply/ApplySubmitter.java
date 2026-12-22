package com.careercopilot.career_copilot_backend.apply;

import com.careercopilot.career_copilot_backend.application.JobApplication;
import java.util.Map;

/**
 * Carries out an approved application. Only ApplyApprovalHandler calls this,
 * and only after the user clicked Approve.
 *
 * Today there is one implementation, TrackerApplySubmitter, because job boards
 * (Greenhouse, Lever, Workday, ...) offer no public API for candidates to
 * apply. A board with a partner API would be a second implementation.
 */
public interface ApplySubmitter {

    /**
     * @param reference    confirmation id, or "manual"
     * @param instructions what the user still has to do, shown in the chat
     */
    record Submission(String reference, String instructions) {
    }

    Submission submit(String userId, JobApplication application, Map<String, Object> approvedPreview);
}
