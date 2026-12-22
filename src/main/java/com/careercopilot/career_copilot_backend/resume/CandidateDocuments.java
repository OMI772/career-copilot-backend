package com.careercopilot.career_copilot_backend.resume;

import com.careercopilot.career_copilot_backend.upload.Upload;
import com.careercopilot.career_copilot_backend.upload.UploadService;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Finds the user's resume or job description for an agent: a file attached to
 * this message first, otherwise the latest one they uploaded earlier.
 */
@Service
public class CandidateDocuments {

    public static final String KIND_RESUME = "resume";
    public static final String KIND_JOB_DESCRIPTION = "jd";

    /** @param text plain text, ready for a prompt */
    public record NamedText(String filename, String text) {
    }

    private final UploadService uploads;
    private final DocumentTextExtractor extractor;

    public CandidateDocuments(UploadService uploads, DocumentTextExtractor extractor) {
        this.uploads = uploads;
        this.extractor = extractor;
    }

    public Optional<NamedText> find(String userId, List<Upload> attachments, String kind) {
        Optional<Upload> upload = attachments.stream().filter(u -> kind.equals(u.kind())).findFirst()
                .or(() -> uploads.latest(userId, kind));
        return upload.map(u -> new NamedText(u.filename(), extractor.extract(uploads.content(u), u.contentType())));
    }
}
