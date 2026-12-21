package com.careercopilot.career_copilot_backend.approval;

import com.careercopilot.career_copilot_backend.approval.ApprovalService.DecisionRequest;
import com.careercopilot.career_copilot_backend.approval.ApprovalService.DecisionResponse;
import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.config.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApprovalController {

    private final ApprovalService approvals;
    private final CurrentUser user;

    public ApprovalController(ApprovalService approvals, CurrentUser user) {
        this.approvals = approvals;
        this.user = user;
    }

    /**
     * POST /approvals/{id}  body: {"decision": "approve" | "reject", "edits": {...}}
     * Optional header Idempotency-Key: a retry with the same key returns the first result.
     * 404 if the id is unknown, 409 if it was already decided.
     */
    @PostMapping("/approvals/{id}")
    public DecisionResponse decide(@PathVariable String id,
                                   @RequestBody(required = false) DecisionRequest body,
                                   @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        return approvals.decide(user.id(), id, body, idempotencyKey);
    }

    @GetMapping("/approvals/{id}")
    public Approval get(@PathVariable String id) {
        return approvals.card(user.id(), id)
                .orElseThrow(() -> ApiException.notFound("Approval " + id + " not found"));
    }
}
