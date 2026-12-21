package com.careercopilot.career_copilot_backend.agent;

/**
 * One specialist agent (resume, interview, apply, linkedin).
 *
 * Two families implement it: the LangChain4j agents in agent.llm (when an
 * LLM provider is configured) and the scripted ones in agent.stub (no LLM).
 * Exactly one bean per name exists at runtime; ChatService looks them up by name.
 */
public interface CopilotAgent {

    /** The name the router picks, e.g. "resume" (see AgentNames). */
    String name();

    /** Handle one user message, reporting progress through {@code events}. */
    void run(AgentContext context, AgentEvents events);
}
