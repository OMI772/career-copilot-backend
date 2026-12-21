package com.careercopilot.career_copilot_backend.application;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class ApplicationRepository extends DocumentRepository<JobApplication> {

    public ApplicationRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "APPLICATION", JobApplication.class, JobApplication::id);
    }

    @Override
    protected String label() {
        return "Application";
    }

    public List<JobApplication> listNewestFirst(String userId) {
        return list(userId).stream()
                .sorted(Comparator.comparing(JobApplication::updatedAt).reversed())
                .toList();
    }
}
