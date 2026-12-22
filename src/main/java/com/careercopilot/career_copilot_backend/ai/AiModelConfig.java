package com.careercopilot.career_copilot_backend.ai;

import com.careercopilot.career_copilot_backend.agent.llm.ScoringAi;
import com.careercopilot.career_copilot_backend.agent.routing.RouterAi;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.anthropic.AnthropicStreamingChatModel;
import dev.langchain4j.model.bedrock.BedrockChatModel;
import dev.langchain4j.model.bedrock.BedrockStreamingChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiStreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;

/**
 * Builds the LLM clients from copilot.ai.* (a factory: one switch decides the
 * provider, everything else only sees the ChatModel / StreamingChatModel
 * interfaces). Switching from Gemini to Claude on Bedrock is a config change.
 *
 *   ChatModel           one request, one full answer   (router, scoring judge)
 *   StreamingChatModel  answer arrives token by token  (the four agents)
 */
@Configuration
@ConditionalOnLlm
public class AiModelConfig {

    static final String DEFAULT_GEMINI_MODEL = "gemini-2.5-flash";
    static final String DEFAULT_ANTHROPIC_MODEL = "claude-sonnet-5-5";
    private static final int MAX_OUTPUT_TOKENS = 4096;

    @Bean
    ChatModel chatModel(CopilotProperties props) {
        CopilotProperties.Ai ai = props.ai();
        return switch (ai.provider()) {
            case "gemini" -> GoogleAiGeminiChatModel.builder()
                    .apiKey(required(ai.apiKey(), "GEMINI_API_KEY"))
                    .modelName(orDefault(ai.model(), DEFAULT_GEMINI_MODEL))
                    .temperature(ai.temperature())
                    .timeout(ai.timeout())
                    .build();
            case "anthropic" -> AnthropicChatModel.builder()
                    .apiKey(required(ai.apiKey(), "ANTHROPIC_API_KEY"))
                    .modelName(orDefault(ai.model(), DEFAULT_ANTHROPIC_MODEL))
                    .maxTokens(MAX_OUTPUT_TOKENS)
                    .timeout(ai.timeout())
                    .build();
            case "bedrock" -> BedrockChatModel.builder()
                    .modelId(required(ai.model(), "AI_MODEL (a Bedrock model or inference profile id)"))
                    .region(Region.of(ai.region()))
                    .build();
            default -> throw unknown(ai.provider());
        };
    }

    @Bean
    StreamingChatModel streamingChatModel(CopilotProperties props) {
        CopilotProperties.Ai ai = props.ai();
        return switch (ai.provider()) {
            case "gemini" -> GoogleAiGeminiStreamingChatModel.builder()
                    .apiKey(required(ai.apiKey(), "GEMINI_API_KEY"))
                    .modelName(orDefault(ai.model(), DEFAULT_GEMINI_MODEL))
                    .temperature(ai.temperature())
                    .timeout(ai.timeout())
                    .build();
            case "anthropic" -> AnthropicStreamingChatModel.builder()
                    .apiKey(required(ai.apiKey(), "ANTHROPIC_API_KEY"))
                    .modelName(orDefault(ai.model(), DEFAULT_ANTHROPIC_MODEL))
                    .maxTokens(MAX_OUTPUT_TOKENS)
                    .timeout(ai.timeout())
                    .build();
            case "bedrock" -> BedrockStreamingChatModel.builder()
                    .modelId(required(ai.model(), "AI_MODEL (a Bedrock model or inference profile id)"))
                    .region(Region.of(ai.region()))
                    .build();
            default -> throw unknown(ai.provider());
        };
    }

    /** The router: a typed AI service that returns a RouteDecision record (structured output). */
    @Bean
    RouterAi routerAi(ChatModel chatModel, PromptLibrary prompts) {
        return AiServices.builder(RouterAi.class)
                .chatModel(chatModel)
                .systemMessageProvider(memoryId -> prompts.get("router"))
                .build();
    }

    /** The interview judge: scores one answer, separately from the agent that asked it. */
    @Bean
    ScoringAi scoringAi(ChatModel chatModel, PromptLibrary prompts) {
        return AiServices.builder(ScoringAi.class)
                .chatModel(chatModel)
                .systemMessageProvider(memoryId -> prompts.get("scoring"))
                .build();
    }

    private static String required(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("copilot.ai.provider is set but " + what + " is missing");
        }
        return value;
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static IllegalStateException unknown(String provider) {
        return new IllegalStateException("Unknown copilot.ai.provider \"" + provider
                + "\"; use stub, gemini, anthropic or bedrock");
    }
}
