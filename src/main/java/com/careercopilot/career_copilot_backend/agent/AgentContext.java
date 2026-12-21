package com.careercopilot.career_copilot_backend.agent;

import com.careercopilot.career_copilot_backend.session.ChatMessage;
import com.careercopilot.career_copilot_backend.upload.Upload;
import java.util.List;
import java.util.Optional;

/**
 * Everything an agent gets to work with for one chat turn.
 *
 * @param userId  whose data the agent may read and write (captured on the request thread)
 * @param history earlier messages in this chat, oldest first (the LLM's memory)
 */
public record AgentContext(String userId, String sessionId, String userText, List<Upload> attachments,
                           List<ChatMessage> history) {

    public Optional<Upload> firstAttachment(String kind) {
        return attachments.stream().filter(u -> kind.equals(u.kind())).findFirst();
    }
}
