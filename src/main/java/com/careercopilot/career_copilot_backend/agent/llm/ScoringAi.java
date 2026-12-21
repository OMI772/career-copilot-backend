package com.careercopilot.career_copilot_backend.agent.llm;

/**
 * "LLM as a judge": a second, separate model call that only scores an answer
 * against a rubric (prompts/scoring.md). Keeping the judge apart from the
 * friendly interviewer makes the scores stricter and more consistent.
 */
public interface ScoringAi {

    AnswerScore score(String questionAndAnswer);
}
