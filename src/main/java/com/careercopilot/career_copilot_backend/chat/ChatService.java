package com.careercopilot.career_copilot_backend.chat;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.CopilotAgent;
import com.careercopilot.career_copilot_backend.agent.HelpResponder;
import com.careercopilot.career_copilot_backend.agent.routing.RouteDecision;
import com.careercopilot.career_copilot_backend.agent.routing.Router;
import com.careercopilot.career_copilot_backend.approval.Approval;
import com.careercopilot.career_copilot_backend.approval.ApprovalService;
import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.session.ChatMessage;
import com.careercopilot.career_copilot_backend.session.ChatSession;
import com.careercopilot.career_copilot_backend.session.Routing;
import com.careercopilot.career_copilot_backend.session.SessionRepository;
import com.careercopilot.career_copilot_backend.upload.Upload;
import com.careercopilot.career_copilot_backend.upload.UploadService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The orchestrator: runs one chat turn.
 *
 *   save user message -> router picks agent -> agent runs (streaming)
 *   -> save assistant message -> "done"
 *
 * The HTTP request returns an SseEmitter immediately; the turn itself runs on
 * a background (virtual) thread and pushes events into that emitter.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final long STREAM_TIMEOUT_MS = Duration.ofMinutes(5).toMillis();
    private static final int MAX_TEXT_CHARS = 20_000;

    private final SessionRepository sessions;
    private final UploadService uploads;
    private final ApprovalService approvals;
    private final Router router;
    private final HelpResponder help;
    private final Map<String, CopilotAgent> agents;
    private final ExecutorService executor;

    /**
     * Spring passes in every CopilotAgent bean (LLM or stub, depending on config);
     * we index them by name so the router's choice ("resume") maps to an agent.
     */
    public ChatService(SessionRepository sessions, UploadService uploads, ApprovalService approvals, Router router,
                       HelpResponder help, List<CopilotAgent> agentList, ExecutorService chatExecutor) {
        this.sessions = sessions;
        this.uploads = uploads;
        this.approvals = approvals;
        this.router = router;
        this.help = help;
        this.agents = agentList.stream().collect(Collectors.toMap(CopilotAgent::name, Function.identity()));
        this.executor = chatExecutor;
    }

    public SseEmitter send(String userId, String sessionId, SendMessageRequest request) {
        // These checks run before streaming starts, so errors are normal JSON 400/404s.
        ChatSession before = sessions.get(userId, sessionId);
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.length() > MAX_TEXT_CHARS) {
            throw ApiException.badRequest("Message is longer than " + MAX_TEXT_CHARS + " characters");
        }
        List<Upload> attachments = uploads.findAll(userId, request == null ? null : request.attachmentIds());
        if (text.isEmpty() && attachments.isEmpty()) {
            throw ApiException.badRequest("text or attachment_ids is required");
        }

        ChatMessage userMessage = ChatMessage.user(Ids.next("msg"), text, attachments);
        String titleSource = !text.isEmpty() ? text : attachments.getFirst().filename();
        sessions.update(userId, sessionId, s -> s.withMessage(userMessage).withTitleFromFirstMessage(titleSource));

        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        AgentContext context = new AgentContext(userId, sessionId, text, attachments, before.messages());
        executor.submit(() -> runTurn(context, before.lastAgent(), emitter));
        return emitter;
    }

    private void runTurn(AgentContext ctx, String lastAgent, SseEmitter emitter) {
        SseTurn turn = new SseTurn(emitter, approvals, ctx.userId(), ctx.sessionId(), Ids.next("msg"));
        RouteDecision route = RouteDecision.none();
        CopilotAgent agent = null;
        try {
            route = router.route(ctx.userText(), !ctx.attachments().isEmpty(), lastAgent);
            agent = route.hasAgent() ? agents.get(route.agent()) : null;
            if (agent != null) {
                turn.agentRouted(agent.name(), route.reason());
                turn.setAuthor(agent.name());
                agent.run(ctx, turn);
            } else {
                help.run(ctx, turn);
            }
            save(ctx, agent, route, turn);
            turn.done();
        } catch (SseTurn.ClientGoneException e) {
            log.info("Client left session {} mid-stream; keeping the partial reply", ctx.sessionId());
            save(ctx, agent, route, turn);
        } catch (Exception e) {
            log.error("Chat turn failed in session {}", ctx.sessionId(), e);
            save(ctx, agent, route, turn);
            turn.error("Something went wrong while answering. Please try again.");
        } finally {
            emitter.complete();
        }
    }

    /** Save what the agent produced as the assistant message (even a partial one). */
    private void save(AgentContext ctx, CopilotAgent agent, RouteDecision route, SseTurn turn) {
        if (turn.content().isEmpty() && turn.toolCalls().isEmpty() && turn.approval() == null) {
            return;                                      // nothing was produced; don't save an empty bubble
        }
        String agentName = agent == null ? null : agent.name();
        Routing routing = agent == null ? null : new Routing(agentName, route.reason());
        // The user may already have clicked Approve while we were still streaming: use the latest status.
        Approval approval = turn.approval() == null ? null
                : approvals.card(ctx.userId(), turn.approval().approvalId()).orElse(turn.approval());
        ChatMessage reply = ChatMessage.assistant(turn.messageId(), agentName, turn.content(), routing,
                turn.toolCalls(), approval);
        try {
            sessions.update(ctx.userId(), ctx.sessionId(), s -> s.withMessage(reply));
        } catch (ApiException e) {
            log.warn("Could not save the reply in session {}: {}", ctx.sessionId(), e.getMessage());
        }
    }
}
