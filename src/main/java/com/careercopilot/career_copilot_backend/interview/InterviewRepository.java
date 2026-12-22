package com.careercopilot.career_copilot_backend.interview;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Finished mock interviews (the Interview page). */
@Repository
public class InterviewRepository extends DocumentRepository<InterviewSession> {

    public InterviewRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "INTERVIEW", InterviewSession.class, InterviewSession::id);
    }

    @Override
    protected String label() {
        return "Interview session";
    }

    public List<InterviewSession> listNewestFirst(String userId) {
        return list(userId).stream()
                .sorted(Comparator.comparing(InterviewSession::date).reversed())
                .toList();
    }
}
