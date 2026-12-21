package com.careercopilot.career_copilot_backend.seed;

import com.careercopilot.career_copilot_backend.application.ApplicationRepository;
import com.careercopilot.career_copilot_backend.application.JobApplication;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import com.careercopilot.career_copilot_backend.interview.InterviewRepository;
import com.careercopilot.career_copilot_backend.interview.InterviewSession;
import com.careercopilot.career_copilot_backend.interview.InterviewSession.TopicScore;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development only: fills the dev user's empty account with four
 * applications and two interviews, so the frontend pages are not blank.
 */
@Component
@ConditionalOnProperty(name = "copilot.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final ApplicationRepository applications;
    private final InterviewRepository interviews;
    private final String userId;

    public DemoDataSeeder(ApplicationRepository applications, InterviewRepository interviews, CopilotProperties props) {
        this.applications = applications;
        this.interviews = interviews;
        this.userId = props.security().devUserId();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!applications.list(userId).isEmpty()) {
            return;
        }
        log.info("Seeding demo data for user {}", userId);
        Instant now = Instant.now();
        app("app_1", "Stripe", "Senior Frontend Engineer", "Greenhouse", "interviewing", now, 12, 2, 86);
        app("app_2", "Datadog", "Software Engineer, UI Platform", "Lever", "submitted", now, 6, 6, 78);
        app("app_3", "Canva", "Frontend Engineer", "LinkedIn Easy Apply", "rejected", now, 21, 9, 64);
        app("app_4", "Atlassian", "Senior Software Engineer", "Workday", "offer", now, 34, 1, 91);

        interviews.save(userId, new InterviewSession("int_2", "Stripe onsite prep", "Senior Frontend Engineer",
                now.minus(Duration.ofDays(1)), 74,
                List.of(new TopicScore("React & state", 88, 3), new TopicScore("System design", 62, 2),
                        new TopicScore("Behavioral", 71, 2)),
                List.of("Cache invalidation strategies", "Quantifying impact in STAR answers")));
        interviews.save(userId, new InterviewSession("int_1", "React fundamentals", "Frontend Engineer",
                now.minus(Duration.ofDays(14)), 82,
                List.of(new TopicScore("React & state", 85, 4), new TopicScore("TypeScript", 80, 3)),
                List.of("ARIA live regions")));
    }

    private void app(String id, String company, String role, String platform, String status, Instant now,
                     int appliedDaysAgo, int updatedDaysAgo, int score) {
        applications.save(userId, new JobApplication(id, company, role, platform, status,
                now.minus(Duration.ofDays(appliedDaysAgo)), now.minus(Duration.ofDays(updatedDaysAgo)), score,
                "https://example.com/jobs/" + company.toLowerCase()));
    }
}
