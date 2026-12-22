package com.careercopilot.career_copilot_backend.approval;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.session.ChatMessage;
import com.careercopilot.career_copilot_backend.session.ChatSession;
import com.careercopilot.career_copilot_backend.session.SessionRepository;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * The human-in-the-loop gate.
 *
 * 1. An agent that wants to send something calls {@link #register}. Nothing is
 *    sent; we only store a pending approval. (The LLM has no "send" tool at all.)
 * 2. The user clicks Approve or Reject -> POST /approvals/{id} -> {@link #decide}.
 * 3. Only after approve does the matching {@link ApprovalHandler} do the real action.
 *
 * Safety properties:
 *  - A decision is claimed with optimistic locking, so two clicks (or two tabs)
 *    can never both approve: the second one gets 409.
 *  - A retried request with the same Idempotency-Key gets the first answer back
 *    instead of 409, so a network retry is safe.
 */
@Service
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);

    /** Body of POST /approvals/{id}. */
    public record DecisionRequest(String decision, Map<String, Object> edits) {
    }

    /** Response of POST /approvals/{id}: new status + the follow-up chat message. */
    public record DecisionResponse(String approvalId, String status, ChatMessage message) {
    }

    private final ApprovalRepository approvals;
    private final SessionRepository sessions;
    private final Map<String, ApprovalHandler> handlers;

    public ApprovalService(ApprovalRepository approvals, SessionRepository sessions, List<ApprovalHandler> handlers) {
        this.approvals = approvals;
        this.sessions = sessions;
        this.handlers = handlers.stream().collect(Collectors.toMap(ApprovalHandler::kind, Function.identity()));
    }

    /** Called during a chat turn: store a pending approval. Nothing is sent yet. */
    public Approval register(String userId, String sessionId, String messageId, String kind,
                             Map<String, Object> preview, String applicationId) {
        if (!handlers.containsKey(kind)) {
            throw new IllegalArgumentException("No approval handler for kind " + kind);
        }
        ApprovalRecord record = new ApprovalRecord(Ids.next("apr"), kind, ApprovalRecord.PENDING,
                new HashMap<>(preview), sessionId, messageId, applicationId, Instant.now(), null, null, null);
        return approvals.create(userId, record).toCard();
    }

    /** The current card, e.g. to embed the latest status when a chat message is saved. */
    public Optional<Approval> card(String userId, String approvalId) {
        return approvals.find(userId, approvalId).map(ApprovalRecord::toCard);
    }

    public DecisionResponse decide(String userId, String approvalId, DecisionRequest request, String idempotencyKey) {
        String decision = request == null ? null : request.decision();
        if (!"approve".equals(decision) && !"reject".equals(decision)) {
            throw ApiException.badRequest("decision must be \"approve\" or \"reject\"");
        }
        ApprovalRecord current = approvals.get(userId, approvalId);
        if (!current.isPending()) {
            return replay(userId, current, idempotencyKey);
        }

        boolean approve = "approve".equals(decision);
        boolean edited = approve && request.edits() != null && !request.edits().isEmpty();
        Map<String, Object> preview = new HashMap<>(current.preview());
        if (edited) {
            preview.putAll(request.edits());           // the user tweaked the cover letter / post text
        }
        String newStatus = approve ? ApprovalRecord.APPROVED : ApprovalRecord.REJECTED;
        String followUpId = Ids.next("msg");

        // Claim the decision. If another request decided first, update() re-reads, sees
        // "not pending" and throws 409, so the action below runs at most once.
        ApprovalRecord decided = approvals.update(userId, approvalId, r -> {
            if (!r.isPending()) {
                throw ApiException.conflict("Approval already " + r.status());
            }
            return r.decide(newStatus, preview, idempotencyKey, followUpId);
        });

        ApprovalHandler handler = handlers.get(decided.kind());
        ChatMessage followUp;
        try {
            followUp = approve
                    ? handler.onApprove(userId, decided, edited, followUpId)
                    : handler.onReject(userId, decided, followUpId);
        } catch (RuntimeException e) {
            log.error("Approved action {} failed; reopening it", approvalId, e);
            approvals.update(userId, approvalId, r -> r.reopen(current.preview()));
            throw e instanceof ApiException api ? api
                    : new ApiException(HttpStatus.BAD_GATEWAY,
                            "Could not complete the action: " + e.getMessage());
        }

        sessions.update(userId, decided.sessionId(), s -> s
                .withMessageChanged(decided.messageId(), m -> m.withApproval(decided.toCard()))
                .withMessage(followUp));
        return new DecisionResponse(approvalId, decided.status(), followUp);
    }

    /** Already decided: same Idempotency-Key = the same answer again; otherwise 409. */
    private DecisionResponse replay(String userId, ApprovalRecord record, String idempotencyKey) {
        if (idempotencyKey == null || !idempotencyKey.equals(record.idempotencyKey())) {
            throw ApiException.conflict("Approval already " + record.status());
        }
        ChatSession session = sessions.get(userId, record.sessionId());
        ChatMessage followUp = session.messages().stream()
                .filter(m -> m.id().equals(record.followUpMessageId()))
                .findFirst()
                .orElse(null);
        return new DecisionResponse(record.approvalId(), record.status(), followUp);
    }
}
