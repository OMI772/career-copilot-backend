package com.careercopilot.career_copilot_backend.interview;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Mock interviews still in progress (one per chat). */
@Repository
public class InterviewRunRepository extends DocumentRepository<InterviewRun> {

    public InterviewRunRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "INTERVIEW_RUN", InterviewRun.class, InterviewRun::id);
    }

    @Override
    protected String label() {
        return "Interview run";
    }
}
