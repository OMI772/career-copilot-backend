package com.careercopilot.career_copilot_backend.agent;

import java.util.Map;

/**
 * How an agent reports progress while it works. The chat layer implements
 * this and turns every call into an SSE event for the browser:
 *
 *   toolStarted / toolFinished / toolFailed  ->  "tool_call" events
 *   token                                    ->  "token" events (the reply, piece by piece)
 *   requestApproval                          ->  "approval_required" event
 *
 * Agents never touch HTTP. The LangChain4j streaming callbacks (partial
 * response, before/after tool execution) call these same methods.
 */
public interface AgentEvents {

    /** A tool is starting. Returns the tool_call_id to pass to toolFinished. */
    String toolStarted(String name, Map<String, Object> args);

    void toolFinished(String toolCallId, String result);

    default void toolFailed(String toolCallId, String error) {
        toolFinished(toolCallId, "Error: " + error);
    }

    /** Stream a piece of the reply text. */
    void token(String text);

    /**
     * Ask the user before doing something irreversible. Nothing is sent; the
     * action runs later, only if they approve (see ApprovalService).
     *
     * @param applicationId the tracked application this approval is about (apply only)
     * @return the approval id
     */
    String requestApproval(String kind, Map<String, Object> preview, String applicationId);

    /** True once this turn has asked for an approval (one approval card per turn). */
    boolean approvalRequested();
}
