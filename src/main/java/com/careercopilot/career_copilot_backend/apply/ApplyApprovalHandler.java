package com.careercopilot.career_copilot_backend.apply;

import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.application.ApplicationStatus;
import com.careercopilot.career_copilot_backend.application.JobApplication;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.approval.ApprovalHandler;
import com.careercopilot.career_copilot_backend.approval.ApprovalRecord;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.session.ChatMessage;
import com.careercopilot.career_copilot_backend.session.ToolCall;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** What happens after the user approves or rejects a prepared job application. */
@Component
public class ApplyApprovalHandler implements ApprovalHandler {

    private final ApplicationRepository applications;
    private final ApplySubmitter submitter;

    public ApplyApprovalHandler(ApplicationRepository applications, ApplySubmitter submitter) {
        this.applications = applications;
        this.submitter = submitter;
    }

    @Override
    public String kind() {
        return Approval.KIND_APPLY;
    }

    @Override
    public ChatMessage onApprove(String userId, ApprovalRecord approval, boolean edited, String messageId) {
        JobApplication app = applications.get(userId, approval.applicationId());
        ApplySubmitter.Submission submission = submitter.submit(userId, app, approval.preview());
        JobApplication submitted = applications.update(userId, app.id(),
                a -> a.withStatus(ApplicationStatus.SUBMITTED));

        List<ToolCall> tools = List.of(
                new ToolCall(Ids.next("tc"), "submit_application", Map.of("platform", app.platform()),
                        "success", "Reference: " + submission.reference(), AgentNames.APPLY),
                new ToolCall(Ids.next("tc"), "update_tracker", Map.of("status", submitted.status()),
                        "success", "Tracked as " + submitted.status(), AgentNames.APPLY));
        String text = "Approved" + (edited ? " with your edits" : "") + ". Your application to **" + app.company()
                + "** is on your [Applications](/applications) list as submitted.\n\n" + submission.instructions();
        return ChatMessage.assistant(messageId, AgentNames.APPLY, text, null, tools, null);
    }

    @Override
    public ChatMessage onReject(String userId, ApprovalRecord approval, String messageId) {
        JobApplication app = applications.update(userId, approval.applicationId(), a ->
                a.statusEnum() == ApplicationStatus.PENDING_APPROVAL ? a.withStatus(ApplicationStatus.DRAFT) : a);
        String text = "Okay, I did **not** submit the " + app.company() + " application. It's saved as a draft.";
        return ChatMessage.assistant(messageId, AgentNames.APPLY, text, null, List.of(), null);
    }
}
