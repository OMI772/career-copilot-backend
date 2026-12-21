package com.careercopilot.career_copilot_backend.chat;

import java.util.List;

/** Body of POST /sessions/{id}/messages: {"text": "...", "attachment_ids": ["upl_..."]} */
public record SendMessageRequest(String text, List<String> attachmentIds) {
}
