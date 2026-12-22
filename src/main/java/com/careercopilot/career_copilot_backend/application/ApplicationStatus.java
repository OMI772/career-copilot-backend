package com.careercopilot.career_copilot_backend.application;

import com.careercopilot.career_copilot_backend.common.ApiException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * The life cycle of a job application, as a small state machine.
 *
 *   draft -> pending_approval -> submitted -> interviewing -> offer
 *                  |                 |             |
 *                  v                 v             v
 *                draft            rejected      rejected      (any open one -> withdrawn)
 *
 * "submitted" is only reached through the approval gate (ApprovalService),
 * never by the LLM and never by a plain PATCH.
 */
public enum ApplicationStatus {
    DRAFT, PENDING_APPROVAL, SUBMITTED, INTERVIEWING, OFFER, REJECTED, WITHDRAWN;

    /** JSON value: lower snake case, e.g. "pending_approval". */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ApplicationStatus from(String value) {
        return Arrays.stream(values())
                .filter(s -> s.value().equals(value))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("Unknown status \"" + value + "\"; use one of "
                        + Arrays.stream(values()).map(ApplicationStatus::value).toList()));
    }

    /** Moves a user may make by hand with PATCH /applications/{id}. */
    public Set<ApplicationStatus> manualNext() {
        return switch (this) {
            case DRAFT -> Set.of(WITHDRAWN);
            case PENDING_APPROVAL -> Set.of(DRAFT, WITHDRAWN);
            case SUBMITTED -> Set.of(INTERVIEWING, REJECTED, OFFER, WITHDRAWN);
            case INTERVIEWING -> Set.of(OFFER, REJECTED, WITHDRAWN);
            case OFFER -> Set.of(WITHDRAWN);
            case REJECTED, WITHDRAWN -> Set.of();
        };
    }
}
