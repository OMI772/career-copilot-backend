package com.careercopilot.career_copilot_backend.approval;

import com.careercopilot.career_copilot_backend.session.ChatMessage;

/**
 * What happens after the user decides, for one kind of approval.
 * ApprovalService picks the handler by {@link #kind()}, so a new kind of
 * gated action (say, "send_email") is a new class, not a new if/else.
 *
 * Both methods return the follow-up chat message to show; they must use
 * {@code messageId} as its id.
 */
public interface ApprovalHandler {

    /** "apply" | "linkedin_post" */
    String kind();

    /** Carry out the real action. Only ever called once per approval. */
    ChatMessage onApprove(String userId, ApprovalRecord approval, boolean edited, String messageId);

    ChatMessage onReject(String userId, ApprovalRecord approval, String messageId);
}
