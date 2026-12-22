package com.careercopilot.career_copilot_backend.approval;

import java.time.Instant;
import java.util.Map;

/**
 * The stored side of an approval: the card the UI shows ({@link #toCard()})
 * plus where it belongs and how it was decided.
 *
 * @param messageId         the assistant message that shows the card
 * @param applicationId     the tracked application (apply approvals only)
 * @param idempotencyKey    the Idempotency-Key header of the deciding request, if any
 * @param followUpMessageId the chat message written after the decision
 */
public record ApprovalRecord(
        String approvalId,
        String kind,
        String status,
        Map<String, Object> preview,
        String sessionId,
        String messageId,
        String applicationId,
        Instant createdAt,
        Instant decidedAt,
        String idempotencyKey,
        String followUpMessageId) {

    public static final String PENDING = "pending";
    public static final String APPROVED = "approved";
    public static final String REJECTED = "rejected";

    public boolean isPending() {
        return PENDING.equals(status);
    }

    public Approval toCard() {
        return new Approval(approvalId, kind, status, preview);
    }

    public ApprovalRecord decide(String newStatus, Map<String, Object> newPreview, String key, String followUpId) {
        return new ApprovalRecord(approvalId, kind, newStatus, newPreview, sessionId, messageId, applicationId,
                createdAt, Instant.now(), key, followUpId);
    }

    /**
     * Back to pending with the preview as it was before the decision, used when
     * carrying out an approved action failed (the user's edits are dropped).
     */
    public ApprovalRecord reopen(Map<String, Object> originalPreview) {
        return new ApprovalRecord(approvalId, kind, PENDING, originalPreview, sessionId, messageId, applicationId,
                createdAt, null, null, null);
    }
}
