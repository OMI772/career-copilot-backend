package com.careercopilot.career_copilot_backend.agent.routing;

/**
 * A LangChain4j "AI service": we only declare the method; LangChain4j builds
 * the implementation, sends the prompt to the model and parses its JSON answer
 * into a RouteDecision (structured output). Built in AiModelConfig.
 */
public interface RouterAi {

    RouteDecision route(String request);
}
