package com.careercopilot.career_copilot_backend.linkedin;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/** Default: no LinkedIn app is connected, so the user posts the approved text themselves. */
@Component
@ConditionalOnExpression("'${copilot.linkedin.access-token:}'.isBlank()")
public class ManualLinkedInPublisher implements LinkedInPublisher {

    @Override
    public Result publish(String postText, List<String> hashtags) {
        return new Result("manual", "No LinkedIn app is connected, so copy the approved text into a new post "
                + "on linkedin.com and attach the PDF.");
    }
}
