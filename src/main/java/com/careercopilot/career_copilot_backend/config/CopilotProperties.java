package com.careercopilot.career_copilot_backend.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the "copilot:" block in application.yml. Spring fills these
 * records at startup, so the rest of the code never reads raw config strings.
 *
 * @param publicBaseUrl  how browsers reach this API; used to build download links
 * @param seedDemoData   put four demo applications and two interviews in an empty account
 */
@ConfigurationProperties(prefix = "copilot")
public record CopilotProperties(
        List<String> corsOrigins,
        String publicBaseUrl,
        boolean seedDemoData,
        Storage storage,
        Ai ai,
        Security security,
        Linkedin linkedin) {

    /**
     * @param type        "memory" (lost on restart) | "dynamodb"
     * @param files       "local" (a folder) | "s3"
     * @param endpoint    only for DynamoDB Local / LocalStack; empty on real AWS
     * @param createTable create the DynamoDB table on startup if it is missing (local only)
     */
    public record Storage(String type, String files, String uploadDir, String tableName, boolean createTable,
                          String bucket, String region, String endpoint) {
    }

    /**
     * @param provider       "stub" (no LLM, scripted replies) | "gemini" | "anthropic" | "bedrock"
     * @param model          model name / Bedrock model id
     * @param memoryMessages how many earlier chat messages the agent sees
     */
    public record Ai(String provider, String model, String apiKey, String region, Double temperature,
                     Duration timeout, int memoryMessages) {
    }

    /**
     * @param enabled   true = every request needs a Cognito JWT
     * @param devUserId the user id used when security is off
     */
    public record Security(boolean enabled, String devUserId) {
    }

    /** Leave accessToken empty to publish manually (copy-paste) instead of through the LinkedIn API. */
    public record Linkedin(String accessToken, String authorUrn, String apiVersion) {
    }
}
