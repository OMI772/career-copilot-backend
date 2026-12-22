package com.careercopilot.career_copilot_backend.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careercopilot.career_copilot_backend.agent.AgentNames;
import com.careercopilot.career_copilot_backend.agent.routing.KeywordRouter;
import com.careercopilot.career_copilot_backend.application.ApplicationStatus;
import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.linkedin.Guardrails;
import com.careercopilot.career_copilot_backend.linkedin.LearningPdfGenerator;
import com.careercopilot.career_copilot_backend.resume.DocumentTextExtractor;
import com.careercopilot.career_copilot_backend.resume.KeywordMatcher;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Fast tests of the plain-Java rules: no Spring, no network. */
class DomainRulesTest {

    private final KeywordRouter router = new KeywordRouter();

    @Test
    void keywordRouterPicksTheRightAgent() {
        assertThat(router.route("Draft a LinkedIn post", false, null).agent()).isEqualTo(AgentNames.LINKEDIN);
        assertThat(router.route("show my applications", false, null).agent()).isEqualTo(AgentNames.APPLY);
        assertThat(router.route("start a mock interview", false, null).agent()).isEqualTo(AgentNames.INTERVIEW);
        assertThat(router.route("here you go", true, null).agent()).isEqualTo(AgentNames.RESUME);
        assertThat(router.route("I would use a queue", false, "interview").agent()).isEqualTo(AgentNames.INTERVIEW);
        assertThat(router.route("hello", false, null).hasAgent()).isFalse();
    }

    @Test
    void keywordMatcherCountsWholeWordsOnly() {
        KeywordMatcher.MatchResult r = new KeywordMatcher()
                .match("I write JavaScript and C++ on AWS.", List.of("Java", "C++", "AWS", "Go"));
        assertThat(r.found()).containsExactly("C++", "AWS");
        assertThat(r.missing()).containsExactly("Java", "Go");
        assertThat(r.score()).isEqualTo(50);
    }

    @Test
    void guardrailsBlockPersonalDataAndWarnOnClaims() {
        Guardrails g = new Guardrails();
        assertThat(Guardrails.passed(g.check("Mail me at jane@example.com", List.of()))).isFalse();
        assertThat(Guardrails.passed(g.check("Key AKIAABCDEFGHIJKLMNOP leaked", List.of()))).isFalse();
        assertThat(Guardrails.passed(g.check("This is confidential", List.of()))).isFalse();
        assertThat(Guardrails.passed(g.check("x".repeat(3001), List.of()))).isFalse();

        List<Guardrails.Result> ok = g.check("We made the build 40% faster.", List.of("#java"));
        assertThat(Guardrails.passed(ok)).isTrue();
        assertThat(ok).anyMatch(r -> r.check().equals("unbacked_claims") && r.status().equals("warn"));
    }

    @Test
    void applicationStatusMachine() {
        assertThat(ApplicationStatus.SUBMITTED.manualNext()).contains(ApplicationStatus.INTERVIEWING);
        assertThat(ApplicationStatus.DRAFT.manualNext()).doesNotContain(ApplicationStatus.SUBMITTED);
        assertThat(ApplicationStatus.from("pending_approval")).isEqualTo(ApplicationStatus.PENDING_APPROVAL);
        assertThatThrownBy(() -> ApplicationStatus.from("hired")).isInstanceOf(ApiException.class);
    }

    @Test
    void pdfRoundTripsThroughTheExtractor() {
        LearningPdfGenerator.Pdf pdf = new LearningPdfGenerator().generate("Caching \u2014 notes \uD83D\uDE80",
                List.of(new LearningPdfGenerator.Section("ETags", "word ".repeat(2000))));
        assertThat(pdf.pages()).isGreaterThan(1);
        String text = new DocumentTextExtractor().extract(pdf.bytes(), "application/pdf");
        assertThat(text).startsWith("Caching - notes ?").contains("ETags");
    }

    @Test
    void plainTextIsNormalised() {
        String text = new DocumentTextExtractor().extract("a\r\n\n\n\nb   c".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        assertThat(text).isEqualTo("a\n\nb c");
    }
}
