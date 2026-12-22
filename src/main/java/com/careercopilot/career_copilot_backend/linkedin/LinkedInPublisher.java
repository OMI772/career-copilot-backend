package com.careercopilot.career_copilot_backend.linkedin;

import java.util.List;

/**
 * Publishes an approved post. Two implementations, picked by configuration:
 *
 *   ManualLinkedInPublisher  no access token: the user copies the text (default)
 *   LinkedInApiPublisher     copilot.linkedin.access-token set: LinkedIn Posts API
 */
public interface LinkedInPublisher {

    /**
     * @param status "published" | "manual"
     * @param detail post URN when published, or instructions when manual
     */
    record Result(String status, String detail) {
    }

    Result publish(String postText, List<String> hashtags);
}
