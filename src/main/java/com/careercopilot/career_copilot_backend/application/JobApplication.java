package com.careercopilot.career_copilot_backend.application;

import java.time.Instant;

/**
 * One job application the Apply agent tracks.
 *
 * @param status    see ApplicationStatus: "draft" | "pending_approval" | "submitted" | ...
 * @param appliedAt null until it is actually submitted
 */
public record JobApplication(
        String id,
        String company,
        String role,
        String platform,
        String status,
        Instant appliedAt,
        Instant updatedAt,
        Integer matchScore,
        String jobUrl) {

    public JobApplication withStatus(ApplicationStatus newStatus) {
        Instant applied = appliedAt == null && newStatus == ApplicationStatus.SUBMITTED ? Instant.now() : appliedAt;
        return new JobApplication(id, company, role, platform, newStatus.value(), applied, Instant.now(),
                matchScore, jobUrl);
    }

    public ApplicationStatus statusEnum() {
        return ApplicationStatus.from(status);
    }
}
