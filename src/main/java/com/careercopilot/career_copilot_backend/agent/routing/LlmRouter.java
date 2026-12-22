package com.careercopilot.career_copilot_backend.agent.routing;

import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Asks the LLM which agent fits. If the model errors or answers with an agent
 * that does not exist, the keyword rules decide instead, so a routing hiccup
 * never breaks the chat.
 */
@Component
@Primary
@ConditionalOnLlm
public class LlmRouter implements Router {

    private static final Logger log = LoggerFactory.getLogger(LlmRouter.class);

    private final RouterAi ai;
    private final KeywordRouter fallback;

    public LlmRouter(RouterAi ai, KeywordRouter fallback) {
        this.ai = ai;
        this.fallback = fallback;
    }

    @Override
    public RouteDecision route(String text, boolean hasAttachments, String lastAgent) {
        String request = """
                Message: %s
                Has attachments: %s
                Agent that answered the previous message: %s""".formatted(text, hasAttachments,
                lastAgent == null ? "none" : lastAgent);
        try {
            RouteDecision decision = ai.route(request);
            if (decision == null) {
                return fallback.route(text, hasAttachments, lastAgent);
            }
            if (!decision.hasAgent()) {
                return RouteDecision.none();
            }
            if (AgentNames.SPECIALISTS.contains(decision.agent())) {
                return decision;
            }
            log.warn("Router picked unknown agent {}; using keyword rules", decision.agent());
        } catch (RuntimeException e) {
            log.warn("LLM routing failed ({}); using keyword rules", e.getMessage());
        }
        return fallback.route(text, hasAttachments, lastAgent);
    }
}
