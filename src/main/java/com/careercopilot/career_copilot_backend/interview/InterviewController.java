package com.careercopilot.career_copilot_backend.interview;

import com.careercopilot.career_copilot_backend.config.CurrentUser;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InterviewController {

    private final InterviewRepository interviews;
    private final CurrentUser user;

    public InterviewController(InterviewRepository interviews, CurrentUser user) {
        this.interviews = interviews;
        this.user = user;
    }

    /** GET /interview/sessions -> the Interview page (scores + weak spots). */
    @GetMapping("/interview/sessions")
    public List<InterviewSession> list() {
        return interviews.listNewestFirst(user.id());
    }

    @GetMapping("/interview/sessions/{id}")
    public InterviewSession get(@PathVariable String id) {
        return interviews.get(user.id(), id);
    }
}
