package com.careercopilot.career_copilot_backend.approval;

import java.util.Map;

/**
 * The "approve / reject" card the UI shows before anything is sent.
 *
 * @param kind    "apply" (submit a job application) | "linkedin_post" (publish a post)
 * @param status  "pending" | "approved" | "rejected"
 * @param preview what will be sent; the user may edit it before approving
 */
public record Approval(String approvalId, String kind, String status, Map<String, Object> preview) {

    public static final String KIND_APPLY = "apply";
    public static final String KIND_LINKEDIN = "linkedin_post";

    public Approval decided(String newStatus, Map<String, Object> newPreview) {
        return new Approval(approvalId, kind, newStatus, newPreview);
    }
}
