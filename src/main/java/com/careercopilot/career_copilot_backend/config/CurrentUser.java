package com.careercopilot.career_copilot_backend.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Who is calling? Every piece of data is stored under this id, so one user
 * never sees another user's chats or applications.
 *
 * Call it on the request thread only: background threads (the chat turn)
 * do not see the security context, so ChatService passes the id along.
 */
@Component
public class CurrentUser {

    private final String devUserId;

    public CurrentUser(CopilotProperties props) {
        this.devUserId = props.security().devUserId();
    }

    public String id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return jwt.getToken().getSubject();          // Cognito "sub": a stable UUID per user
        }
        return devUserId;
    }
}
