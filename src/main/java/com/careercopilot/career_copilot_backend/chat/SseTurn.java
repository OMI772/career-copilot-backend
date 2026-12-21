package com.careercopilot.career_copilot_backend.chat;

import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.approval.ApprovalService;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.session.ToolCall;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * One chat turn in progress. It adapts the agent's AgentEvents calls to the
 * SSE protocol the frontend speaks, and at the same time records them so
 * ChatService can save the finished assistant message.
 *
 * Each SSE event looks like:
 *   event: token
 *   data: {"id":"evt_..","invocation_id":"inv_..","author":"resume","timestamp":"..","type":"token","text":"Hi "}
 *
 * Methods are synchronized: LangChain4j may call back from its own threads
 * (e.g. a tool result while text is streaming), and events must not interleave.
 */
class SseTurn implements AgentEvents {

    /** Thrown when the browser has gone away (tab closed, Stop pressed). */
    static class ClientGoneException extends RuntimeException {
        ClientGoneException(Throwable cause) {
            super(cause);
        }
    }

    private final SseEmitter emitter;
    private final ApprovalService approvals;
    private final String userId;
    private final String sessionId;
    private final String messageId;
    private final String invocationId = Ids.next("inv");

    private String author = AgentNames.ORCHESTRATOR;
    private final StringBuilder content = new StringBuilder();
    private final List<ToolCall> toolCalls = new ArrayList<>();
    private Approval approval;

    SseTurn(SseEmitter emitter, ApprovalService approvals, String userId, String sessionId, String messageId) {
        this.emitter = emitter;
        this.approvals = approvals;
        this.userId = userId;
        this.sessionId = sessionId;
        this.messageId = messageId;
    }

    /** Which agent is speaking from now on (sets "author" on events). */
    synchronized void setAuthor(String author) {
        this.author = author;
    }

    // ------------------------------------------------------------ AgentEvents

    @Override
    public synchronized String toolStarted(String name, Map<String, Object> args) {
        ToolCall call = new ToolCall(Ids.next("tc"), name, args, "running", null, author);
        toolCalls.add(call);
        send("tool_call", Map.of("tool_call_id", call.id(), "name", name, "args", args, "status", "running"));
        return call.id();
    }

    @Override
    public synchronized void toolFinished(String toolCallId, String result) {
        finish(toolCallId, "success", result);
    }

    @Override
    public synchronized void toolFailed(String toolCallId, String error) {
        finish(toolCallId, "error", error);
    }

    @Override
    public synchronized void token(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        content.append(text);
        send("token", Map.of("text", text));
    }

    @Override
    public synchronized String requestApproval(String kind, Map<String, Object> preview, String applicationId) {
        if (approval != null) {
            throw new IllegalStateException("Only one approval per turn");
        }
        approval = approvals.register(userId, sessionId, messageId, kind, preview, applicationId);
        send("approval_required", Map.of("approval_id", approval.approvalId(), "kind", kind,
                "preview", approval.preview()));
        return approval.approvalId();
    }

    @Override
    public synchronized boolean approvalRequested() {
        return approval != null;
    }

    // -------------------------------------------------------- used by ChatService

    synchronized void agentRouted(String agent, String reason) {
        send("agent_routed", Map.of("agent", agent, "reason", reason));
    }

    synchronized void done() {
        send("done", Map.of("message_id", messageId));
    }

    synchronized void error(String message) {
        try {
            send("error", Map.of("message", message));
        } catch (ClientGoneException ignored) {
            // nobody is listening any more; nothing to do
        }
    }

    synchronized String content() {
        return content.toString();
    }

    synchronized List<ToolCall> toolCalls() {
        return List.copyOf(toolCalls);
    }

    synchronized Approval approval() {
        return approval;
    }

    String messageId() {
        return messageId;
    }

    private void finish(String toolCallId, String status, String result) {
        for (int i = 0; i < toolCalls.size(); i++) {
            ToolCall c = toolCalls.get(i);
            if (c.id().equals(toolCallId)) {
                ToolCall done = new ToolCall(c.id(), c.name(), c.args(), status, result, c.author());
                toolCalls.set(i, done);
                send("tool_call", Map.of("tool_call_id", done.id(), "name", done.name(), "args", done.args(),
                        "status", status, "result", result == null ? "" : result));
                return;
            }
        }
    }

    /** Wrap the payload in the common envelope and write one SSE event. */
    private void send(String type, Map<String, Object> payload) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", Ids.next("evt"));
        data.put("invocation_id", invocationId);
        data.put("author", author);
        data.put("timestamp", Instant.now().toString());
        data.put("type", type);
        data.putAll(payload);
        try {
            emitter.send(SseEmitter.event().name(type).data(data));
        } catch (IOException | IllegalStateException e) {
            throw new ClientGoneException(e);
        }
    }
}
