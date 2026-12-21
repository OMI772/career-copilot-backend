package com.careercopilot.career_copilot_backend.session;

import java.util.Map;

/**
 * One tool an agent ran while answering, e.g. parse_job_description.
 * The UI shows these as expandable chips under the assistant message.
 *
 * @param status "running" | "success" | "error"
 * @param author which agent ran it (resume, apply, ...)
 */
public record ToolCall(String id, String name, Map<String, Object> args, String status, String result, String author) {
}
