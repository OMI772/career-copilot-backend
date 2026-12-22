package com.careercopilot.career_copilot_backend.linkedin;

import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.approval.ApprovalHandler;
import com.careercopilot.career_copilot_backend.approval.ApprovalRecord;
import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.session.ChatMessage;
import com.careercopilot.career_copilot_backend.session.ToolCall;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** What happens after the user approves or rejects a LinkedIn draft. */
@Component
public class LinkedInApprovalHandler implements ApprovalHandler {

    private final LinkedInPublisher publisher;
    private final Guardrails guardrails;

    public LinkedInApprovalHandler(LinkedInPublisher publisher, Guardrails guardrails) {
        this.publisher = publisher;
        this.guardrails = guardrails;
    }

    @Override
    public String kind() {
        return Approval.KIND_LINKEDIN;
    }

    @Override
    public ChatMessage onApprove(String userId, ApprovalRecord approval, boolean edited, String messageId) {
        String text = String.valueOf(approval.preview().getOrDefault("post_text", ""));
        List<String> hashtags = hashtags(approval.preview().get("hashtags"));

        // The user may have edited the text on the card: check it again before it goes out.
        List<Guardrails.Result> checks = guardrails.check(text, hashtags);
        if (!Guardrails.passed(checks)) {
            String why = checks.stream().filter(Guardrails.Result::failed).map(Guardrails.Result::detail)
                    .findFirst().orElse("a guardrail failed");
            throw ApiException.badRequest("Your edited post did not pass the checks: " + why);
        }

        LinkedInPublisher.Result result = publisher.publish(text, hashtags);
        ToolCall call = new ToolCall(Ids.next("tc"), "publish_linkedin_post", Map.of("hashtags", hashtags),
                "success", result.status() + ": " + result.detail(), AgentNames.LINKEDIN);
        String reply = "published".equals(result.status())
                ? "Posted to LinkedIn" + (edited ? " with your edits" : "") + ". The learning PDF **"
                        + approval.preview().get("pdf_title") + "** is ready to add from the "
                        + "[download link](" + approval.preview().get("pdf_url") + ")."
                : "Approved" + (edited ? " with your edits" : "") + ". " + result.detail()
                        + " The PDF is [here](" + approval.preview().get("pdf_url") + ").";
        return ChatMessage.assistant(messageId, AgentNames.LINKEDIN, reply, null, List.of(call), null);
    }

    @Override
    public ChatMessage onReject(String userId, ApprovalRecord approval, String messageId) {
        return ChatMessage.assistant(messageId, AgentNames.LINKEDIN, "Discarded the draft. Nothing was posted.",
                null, List.of(), null);
    }

    private static List<String> hashtags(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
