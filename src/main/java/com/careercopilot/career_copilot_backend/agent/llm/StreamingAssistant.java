package com.careercopilot.career_copilot_backend.agent.llm;

import dev.langchain4j.service.TokenStream;

/**
 * The one AI-service interface all four agents share. LangChain4j implements
 * it at runtime; what differs per agent is the system prompt and the tools
 * passed to the builder (see LlmAgentRunner).
 */
public interface StreamingAssistant {

    TokenStream chat(String userMessage);
}
