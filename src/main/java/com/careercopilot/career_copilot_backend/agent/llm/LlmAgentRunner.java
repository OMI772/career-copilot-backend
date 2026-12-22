package com.careercopilot.career_copilot_backend.agent.llm;

import com.careercopilot.career_copilot_backend.agent.AgentContext;
import com.careercopilot.career_copilot_backend.agent.AgentEvents;
import com.careercopilot.career_copilot_backend.ai.ConditionalOnLlm;
import com.careercopilot.career_copilot_backend.ai.PromptLibrary;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import com.careercopilot.career_copilot_backend.upload.Upload;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs one agent turn with LangChain4j and translates its streaming callbacks
 * into our AgentEvents (and so into SSE events for the browser):
 *
 *   beforeToolExecution  ->  toolStarted   ("tool_call", status running)
 *   onToolExecuted       ->  toolFinished  ("tool_call", status success / error)
 *   onPartialResponse    ->  token         ("token")
 *   onCompleteResponse   ->  turn done
 *
 * Memory: the chat's earlier messages are loaded from the session into a fresh
 * ChatMemory every turn, so the server keeps no state between requests (any
 * ECS task can serve any message).
 */
@Component
@ConditionalOnLlm
public class LlmAgentRunner {

    private static final Duration TURN_TIMEOUT = Duration.ofMinutes(4);
    private static final int MAX_TOOL_RESULT_CHARS = 2_000;

    private final StreamingChatModel model;
    private final PromptLibrary prompts;
    private final JsonMapper json;
    private final int memoryMessages;

    public LlmAgentRunner(StreamingChatModel model, PromptLibrary prompts, JsonMapper json, CopilotProperties props) {
        this.model = model;
        this.prompts = prompts;
        this.json = json;
        this.memoryMessages = props.ai().memoryMessages();
    }

    /**
     * @param promptName system prompt file (prompts/&lt;name&gt;.md)
     * @param tools      objects whose @Tool methods the model may call
     */
    public void run(String promptName, AgentContext ctx, AgentEvents events, Object... tools) {
        String systemPrompt = prompts.get(promptName);
        StreamingAssistant assistant = AiServices.builder(StreamingAssistant.class)
                .streamingChatModel(model)
                .chatMemory(memoryFor(ctx))
                .systemMessageProvider(memoryId -> systemPrompt)
                .tools(tools)
                .build();

        Map<String, String> runningCalls = new ConcurrentHashMap<>();
        CompletableFuture<Void> finished = new CompletableFuture<>();

        assistant.chat(currentMessage(ctx.userText(), ctx.attachments()))
                .onPartialResponse(events::token)
                .beforeToolExecution(before -> runningCalls.put(key(before.request()),
                        events.toolStarted(before.request().name(), args(before.request().arguments()))))
                .onToolExecuted(done -> {
                    String id = runningCalls.remove(key(done.request()));
                    if (id == null) {
                        return;
                    }
                    if (done.hasFailed()) {
                        events.toolFailed(id, shorten(done.result()));
                    } else {
                        events.toolFinished(id, shorten(done.result()));
                    }
                })
                .onCompleteResponse(response -> finished.complete(null))
                .onError(finished::completeExceptionally)
                .start();

        try {
            finished.get(TURN_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException re ? re : new IllegalStateException(e.getCause());
        } catch (TimeoutException e) {
            throw new IllegalStateException("The model did not finish within " + TURN_TIMEOUT.toMinutes() + " minutes");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        }
    }

    /** The chat so far, as LangChain4j messages: newest N, merged so roles alternate, starting with the user. */
    MessageWindowChatMemory memoryFor(AgentContext ctx) {
        List<ChatMessage> messages = new ArrayList<>();
        String lastRole = null;
        StringBuilder buffer = new StringBuilder();
        for (var m : ctx.history()) {
            String text = "user".equals(m.role()) ? currentMessage(m.content(), m.attachments()) : m.content();
            if (text == null || text.isBlank()) {
                continue;
            }
            if (m.role().equals(lastRole)) {
                buffer.append("\n\n").append(text);       // two messages in a row from one side: merge
                continue;
            }
            flush(messages, lastRole, buffer);
            lastRole = m.role();
            buffer = new StringBuilder(text);
        }
        flush(messages, lastRole, buffer);

        List<ChatMessage> recent = new ArrayList<>(messages.subList(Math.max(0, messages.size() - memoryMessages),
                messages.size()));
        while (!recent.isEmpty() && !(recent.getFirst() instanceof UserMessage)) {
            recent.removeFirst();                          // some providers require the user to speak first
        }
        // Room for this turn too: the new message plus tool calls and results.
        MessageWindowChatMemory memory = MessageWindowChatMemory.withMaxMessages(memoryMessages + 60);
        recent.forEach(memory::add);
        return memory;
    }

    private static void flush(List<ChatMessage> messages, String role, StringBuilder text) {
        if (role == null || text.isEmpty()) {
            return;
        }
        messages.add("user".equals(role) ? UserMessage.from(text.toString()) : AiMessage.from(text.toString()));
    }

    static String currentMessage(String text, List<Upload> attachments) {
        String body = text == null || text.isBlank() ? "(no text; see the attached files)" : text;
        if (attachments == null || attachments.isEmpty()) {
            return body;
        }
        return body + "\n\n[Attached files: " + attachments.stream()
                .map(a -> a.filename() + " (kind: " + a.kind() + ")")
                .collect(Collectors.joining(", ")) + "]";
    }

    private Map<String, Object> args(String arguments) {
        if (arguments == null || arguments.isBlank()) {
            return Map.of();
        }
        try {
            return json.readValue(arguments, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (RuntimeException e) {
            return Map.of("raw", arguments);
        }
    }

    /** Gemini sends no tool-call ids, so fall back to name + arguments to pair start and finish. */
    private static String key(ToolExecutionRequest request) {
        return request.id() != null ? request.id() : request.name() + "|" + request.arguments();
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > MAX_TOOL_RESULT_CHARS ? text.substring(0, MAX_TOOL_RESULT_CHARS) + "..." : text;
    }
}
