package com.careercopilot.career_copilot_backend.session;

import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.upload.Upload;
import java.time.Instant;
import java.util.List;

/**
 * One message in a chat. Records are immutable: to change one (e.g. when an
 * approval is decided) we build a copy with {@link #withApproval}.
 *
 * @param role        "user" | "assistant"
 * @param agent       which agent wrote it (null for user messages)
 * @param routing     orchestrator's choice for this turn (assistant only)
 * @param approval    pending/decided approval card, if the agent asked for one
 * @param attachments files the user attached (user messages only)
 */
public record ChatMessage(
        String id,
        String role,
        String agent,
        String content,
        Instant createdAt,
        Routing routing,
        List<ToolCall> toolCalls,
        Approval approval,
        List<Upload> attachments) {

    public static ChatMessage user(String id, String text, List<Upload> attachments) {
        return new ChatMessage(id, "user", null, text, Instant.now(), null, List.of(), null, attachments);
    }

    public static ChatMessage assistant(String id, String agent, String content, Routing routing,
                                        List<ToolCall> toolCalls, Approval approval) {
        return new ChatMessage(id, "assistant", agent, content, Instant.now(), routing, toolCalls, approval, List.of());
    }

    public ChatMessage withApproval(Approval newApproval) {
        return new ChatMessage(id, role, agent, content, createdAt, routing, toolCalls, newApproval, attachments);
    }
}
