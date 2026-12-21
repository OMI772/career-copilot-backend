package com.careercopilot.career_copilot_backend.chat;

import com.careercopilot.career_copilot_backend.config.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class ChatController {

    private final ChatService chat;
    private final CurrentUser user;

    public ChatController(ChatService chat, CurrentUser user) {
        this.chat = chat;
        this.user = user;
    }

    /**
     * POST /sessions/{id}/messages  body: {"text": "...", "attachment_ids": [...]}
     *
     * Returns text/event-stream: the connection stays open and events arrive
     * one by one (agent_routed, tool_call, token..., approval_required, done).
     */
    @PostMapping(path = "/sessions/{id}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter send(@PathVariable String id, @RequestBody(required = false) SendMessageRequest body) {
        return chat.send(user.id(), id, body);
    }
}
