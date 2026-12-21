package com.careercopilot.career_copilot_backend.approval;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class ApprovalRepository extends DocumentRepository<ApprovalRecord> {

    public ApprovalRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "APPROVAL", ApprovalRecord.class, ApprovalRecord::approvalId);
    }

    @Override
    protected String label() {
        return "Approval";
    }
}
