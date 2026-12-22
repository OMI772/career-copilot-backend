package com.careercopilot.career_copilot_backend.session;

import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.config.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRUD for chats. Sending a message lives in ChatController because it
 * streams, which works differently from these request/response endpoints.
 */
@RestController
@RequestMapping("/sessions")
public class SessionController {

    /** Body of POST /sessions. Every field is optional. */
    public record CreateSessionRequest(@Size(max = 120) String title) {
    }

    /** Body of PATCH /sessions/{id} (rename). */
    public record RenameSessionRequest(@NotBlank @Size(max = 120) String title) {
    }

    private final SessionRepository sessions;
    private final CurrentUser user;

    public SessionController(SessionRepository sessions, CurrentUser user) {
        this.sessions = sessions;
        this.user = user;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionSummary create(@Valid @RequestBody(required = false) CreateSessionRequest body) {
        ChatSession session = ChatSession.start(Ids.next("ses"), body == null ? null : body.title());
        return SessionSummary.of(sessions.create(user.id(), session));
    }

    @GetMapping
    public List<SessionSummary> list() {
        return sessions.listNewestFirst(user.id()).stream().map(SessionSummary::of).toList();
    }

    @GetMapping("/{id}")
    public ChatSession get(@PathVariable String id) {
        return sessions.get(user.id(), id);
    }

    @PatchMapping("/{id}")
    public SessionSummary rename(@PathVariable String id, @Valid @RequestBody RenameSessionRequest body) {
        return SessionSummary.of(sessions.update(user.id(), id, s -> s.withTitle(body.title().trim())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        sessions.delete(user.id(), id);
    }
}
