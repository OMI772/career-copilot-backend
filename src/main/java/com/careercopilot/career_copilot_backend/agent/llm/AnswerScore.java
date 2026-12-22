package com.careercopilot.career_copilot_backend.agent.llm;

/**
 * The scoring judge's verdict on one interview answer (structured output).
 *
 * @param score    1 (poor) to 10 (excellent)
 * @param feedback what was good and what would raise the score
 */
public record AnswerScore(int score, String feedback) {
}
