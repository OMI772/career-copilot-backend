package com.careercopilot.career_copilot_backend.upload;

import com.careercopilot.career_copilot_backend.storage.DocumentRepository;
import com.careercopilot.career_copilot_backend.storage.DocumentStore;
import java.util.Comparator;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** File metadata (the bytes themselves are in FileStorage). */
@Repository
public class UploadRepository extends DocumentRepository<Upload> {

    public UploadRepository(DocumentStore store, JsonMapper json) {
        super(store, json, "UPLOAD", Upload.class, Upload::id);
    }

    @Override
    protected String label() {
        return "Upload";
    }

    /** The most recent upload of a kind, e.g. the user's latest resume. */
    public Optional<Upload> latest(String userId, String kind) {
        return list(userId).stream()
                .filter(u -> kind.equals(u.kind()))
                .max(Comparator.comparing(Upload::createdAt));
    }
}
