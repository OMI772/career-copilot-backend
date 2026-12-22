package com.careercopilot.career_copilot_backend.linkedin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Checks a LinkedIn draft before the user ever sees an Approve button.
 * Plain rules, not an LLM: they are fast, free, and always give the same answer.
 *
 *   "fail" blocks the post (the agent must rewrite it)
 *   "warn" is shown on the approval card, the user decides
 */
@Component
public class Guardrails {

    /** One check's outcome, shown in the approval card: {check, status, detail}. */
    public record Result(String check, String status, String detail) {

        public boolean failed() {
            return "fail".equals(status);
        }
    }

    static final int MAX_POST_CHARS = 3000;          // LinkedIn's limit for a post
    static final int MAX_HASHTAGS = 5;

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{8,}\\d");
    private static final Pattern SECRET = Pattern.compile("\\b(AKIA[0-9A-Z]{16}|sk-[A-Za-z0-9]{20,}|ghp_[A-Za-z0-9]{30,})\\b");
    private static final Pattern CONFIDENTIAL_WORDS = Pattern.compile(
            "\\b(confidential|internal only|under nda|not public yet|do not share)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLAIM = Pattern.compile("\\b\\d+(\\.\\d+)?\\s?(%|x\\b|percent)", Pattern.CASE_INSENSITIVE);
    private static final List<String> BLOCKED_WORDS = List.of("damn", "shit", "fuck", "crap");

    public List<Result> check(String postText, List<String> hashtags) {
        String text = postText == null ? "" : postText;
        List<Result> results = new ArrayList<>();
        results.add(confidential(text));
        results.add(claims(text));
        results.add(tone(text));
        results.add(length(text, hashtags == null ? List.of() : hashtags));
        return List.copyOf(results);
    }

    public static boolean passed(List<Result> results) {
        return results.stream().noneMatch(Result::failed);
    }

    private static Result confidential(String text) {
        if (SECRET.matcher(text).find()) {
            return new Result("confidential_info", "fail", "Looks like an API key or token. Remove it.");
        }
        if (EMAIL.matcher(text).find() || PHONE.matcher(text).find()) {
            return new Result("confidential_info", "fail", "Contains an email address or phone number.");
        }
        if (CONFIDENTIAL_WORDS.matcher(text).find()) {
            return new Result("confidential_info", "fail", "Mentions confidential or internal-only information.");
        }
        return new Result("confidential_info", "pass", "No confidential data found.");
    }

    private static Result claims(String text) {
        long count = CLAIM.matcher(text).results().count();
        return count == 0
                ? new Result("unbacked_claims", "pass", "No unsupported numbers.")
                : new Result("unbacked_claims", "warn",
                        count + " number(s) like a % or \"10x\": make sure you can back them up.");
    }

    private static Result tone(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String word : BLOCKED_WORDS) {
            if (Pattern.compile("\\b" + word + "\\b").matcher(lower).find()) {
                return new Result("tone", "fail", "Contains profanity.");
            }
        }
        long shouting = Pattern.compile("\\b[A-Z]{4,}\\b").matcher(text).results().count();
        if (shouting > 3 || text.contains("!!!")) {
            return new Result("tone", "warn", "Reads as shouty (many CAPITALS or \"!!!\").");
        }
        return new Result("tone", "pass", "Professional and first-person.");
    }

    private static Result length(String text, List<String> hashtags) {
        int total = text.length() + hashtags.stream().mapToInt(h -> h.length() + 1).sum();
        if (text.isBlank()) {
            return new Result("length", "fail", "The post is empty.");
        }
        if (total > MAX_POST_CHARS) {
            return new Result("length", "fail", total + " characters; LinkedIn allows " + MAX_POST_CHARS + ".");
        }
        if (hashtags.size() > MAX_HASHTAGS) {
            return new Result("length", "warn", hashtags.size() + " hashtags; 3 to 5 read better.");
        }
        return new Result("length", "pass", total + " characters.");
    }
}
