package com.careercopilot.career_copilot_backend.linkedin;

import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Publishes through LinkedIn's Posts API (POST https://api.linkedin.com/rest/posts).
 *
 * Needs a LinkedIn developer app with the "Share on LinkedIn" product, a member
 * access token with the w_member_social scope, and the author URN
 * ("urn:li:person:<id>"). The PDF is not attached through the API (that needs
 * the separate Documents upload flow); the reply says so.
 */
@Component
@ConditionalOnExpression("!'${copilot.linkedin.access-token:}'.isBlank()")
public class LinkedInApiPublisher implements LinkedInPublisher {

    private final RestClient http;
    private final String authorUrn;

    public LinkedInApiPublisher(CopilotProperties props) {
        CopilotProperties.Linkedin cfg = props.linkedin();
        this.authorUrn = cfg.authorUrn();
        this.http = RestClient.builder()
                .baseUrl("https://api.linkedin.com")
                .defaultHeader("Authorization", "Bearer " + cfg.accessToken())
                .defaultHeader("LinkedIn-Version", cfg.apiVersion())
                .defaultHeader("X-Restli-Protocol-Version", "2.0.0")
                .build();
    }

    @Override
    public Result publish(String postText, List<String> hashtags) {
        String commentary = escape(postText + (hashtags.isEmpty() ? "" : "\n\n" + String.join(" ", hashtags)));
        ResponseEntity<Void> res = http.post()
                .uri("/rest/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "author", authorUrn,
                        "commentary", commentary,
                        "visibility", "PUBLIC",
                        "distribution", Map.of(
                                "feedDistribution", "MAIN_FEED",
                                "targetEntities", List.of(),
                                "thirdPartyDistributionChannels", List.of()),
                        "lifecycleState", "PUBLISHED",
                        "isReshareDisabledByAuthor", false))
                .retrieve()
                .toBodilessEntity();
        String urn = res.getHeaders().getFirst("x-restli-id");
        return new Result("published", urn == null ? "Published" : urn);
    }

    /** LinkedIn's "little text" format reserves these characters; escape them so they show as typed. */
    static String escape(String text) {
        return text.replaceAll("([\\\\|{}@\\[\\]()<>#*_~])", "\\\\$1");
    }
}
