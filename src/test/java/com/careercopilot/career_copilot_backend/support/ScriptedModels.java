package com.careercopilot.career_copilot_backend.support;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fake LLMs with a fixed script, so the LangChain4j path (router, agents,
 * tools, streaming bridge) can be tested without network or API keys.
 */
public final class ScriptedModels {

    private ScriptedModels() {
    }

    /** Non-streaming model: plays the router and the interview judge. */
    public static class Chat implements ChatModel {
        @Override
        public ChatResponse doChat(ChatRequest request) {
            String system = request.messages().stream().filter(m -> m instanceof SystemMessage)
                    .map(m -> ((SystemMessage) m).text()).findFirst().orElse("");
            String user = lastUserText(request.messages()).toLowerCase(Locale.ROOT);
            String json;
            if (system.contains("interview judge")) {
                json = "{\"score\": 8, \"feedback\": \"Clear answer. Add a number.\"}";
            } else if (user.contains("explode")) {
                throw new IllegalStateException("model unavailable");
            } else if (user.contains("linkedin")) {
                json = "{\"agent\": \"linkedin\", \"reason\": \"The user wants to share a learning post.\"}";
            } else if (user.contains("apply")) {
                json = "{\"agent\": \"apply\", \"reason\": \"The user wants to apply to a job.\"}";
            } else {
                json = "{\"agent\": \"none\", \"reason\": \"\"}";
            }
            return ChatResponse.builder().aiMessage(AiMessage.from(json)).build();
        }
    }

    /** Streaming model: calls the agent's "prepare" tool once, then streams a short reply. */
    public static class Streaming implements StreamingChatModel {
        @Override
        public void doChat(ChatRequest request, StreamingChatResponseHandler handler) {
            boolean toolDone = request.messages().stream().anyMatch(m -> m instanceof ToolExecutionResultMessage);
            Set<String> tools = request.toolSpecifications() == null ? Set.of()
                    : request.toolSpecifications().stream().map(ToolSpecification::name).collect(Collectors.toSet());
            if (!toolDone && tools.contains("prepare_application")) {
                callTool(handler, "prepare_application", """
                        {"company": "Initech", "role": "Platform Engineer", "platform": "Lever",
                         "jobUrl": "https://example.com/jobs/1", "location": "Remote", "matchScore": 77,
                         "resumeFilename": "cv.pdf", "coverLetter": "Dear Initech team",
                         "answers": [{"question": "Visa sponsorship needed?", "answer": "No"}]}""");
                return;
            }
            if (!toolDone && tools.contains("prepare_linkedin_post")) {
                callTool(handler, "prepare_linkedin_post", """
                        {"postText": "I learned how ETags make polling cheap. What do you use?",
                         "hashtags": ["webdev", "#http"], "pdfTitle": "ETags in practice",
                         "sections": [{"heading": "What an ETag is", "body": "A version tag for a resource."},
                                      {"heading": "Why it helps", "body": "Unchanged data costs a 304."}]}""");
                return;
            }
            for (String piece : List.of("Please ", "review ", "the ", "card.")) {
                handler.onPartialResponse(piece);
            }
            handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from("Please review the card.")).build());
        }

        private static void callTool(StreamingChatResponseHandler handler, String name, String arguments) {
            ToolExecutionRequest call = ToolExecutionRequest.builder().id("call_" + name).name(name)
                    .arguments(arguments).build();
            handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from(call)).build());
        }
    }

    private static String lastUserText(List<ChatMessage> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage u) {
                return u.singleText();
            }
        }
        return "";
    }
}
