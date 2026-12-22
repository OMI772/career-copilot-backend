package com.careercopilot.career_copilot_backend.resume;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * A deterministic match score: which required skills appear in the resume?
 *
 * The LLM is good at reading a job description and listing its skills, but
 * bad at counting consistently. So the agent extracts the skills and this
 * plain code does the counting: the same input always gives the same score.
 */
@Component
public class KeywordMatcher {

    /** @param score 0-100: the share of required skills found */
    public record MatchResult(int score, List<String> found, List<String> missing) {
    }

    public MatchResult match(String resumeText, List<String> requiredSkills) {
        String text = resumeText.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String skill : requiredSkills) {
            if (skill == null || skill.isBlank()) {
                continue;
            }
            String s = skill.trim();
            // Word boundaries, but allow symbols like "C++" or "Node.js".
            Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(s.toLowerCase(Locale.ROOT)) + "(?![a-z0-9])");
            (p.matcher(text).find() ? found : missing).add(s);
        }
        int total = found.size() + missing.size();
        int score = total == 0 ? 0 : (int) Math.round(100.0 * found.size() / total);
        return new MatchResult(score, List.copyOf(found), List.copyOf(missing));
    }
}
