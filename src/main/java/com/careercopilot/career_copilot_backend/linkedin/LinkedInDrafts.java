package com.careercopilot.career_copilot_backend.linkedin;

import com.careercopilot.career_copilot_backend.linkedin.LearningPdfGenerator.Section;
import com.careercopilot.career_copilot_backend.upload.Upload;
import com.careercopilot.career_copilot_backend.upload.UploadService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Prepares a LinkedIn post for approval: run the guardrails, and only if
 * nothing failed, build the learning PDF and the preview for the approval card.
 * Used by both the real LinkedIn agent and the stub.
 */
@Service
public class LinkedInDrafts {

    /**
     * @param preview null when a guardrail failed; otherwise the approval card content
     */
    public record Draft(List<Guardrails.Result> guardrails, Map<String, Object> preview) {

        public boolean ready() {
            return preview != null;
        }
    }

    private final Guardrails guardrails;
    private final LearningPdfGenerator pdfs;
    private final UploadService uploads;

    public LinkedInDrafts(Guardrails guardrails, LearningPdfGenerator pdfs, UploadService uploads) {
        this.guardrails = guardrails;
        this.pdfs = pdfs;
        this.uploads = uploads;
    }

    public Draft prepare(String userId, String postText, List<String> hashtags, String pdfTitle,
                         List<Section> sections) {
        List<String> tags = hashtags == null ? List.of() : hashtags.stream()
                .map(String::trim).filter(h -> !h.isEmpty())
                .map(h -> h.startsWith("#") ? h : "#" + h)
                .toList();
        List<Guardrails.Result> checks = guardrails.check(postText, tags);
        if (!Guardrails.passed(checks)) {
            return new Draft(checks, null);
        }

        LearningPdfGenerator.Pdf pdf = pdfs.generate(pdfTitle, sections == null ? List.of() : sections);
        String filename = pdfTitle.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("(^-|-$)", "").toLowerCase() + ".pdf";
        Upload stored = uploads.storeBytes(userId, filename, "learning_pdf", "application/pdf", pdf.bytes());

        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("post_text", postText);
        preview.put("hashtags", tags);
        preview.put("pdf_title", pdfTitle);
        preview.put("pdf_url", stored.url());
        preview.put("pdf_upload_id", stored.id());
        preview.put("pdf_pages", pdf.pages());
        preview.put("guardrails", checks.stream()
                .map(r -> Map.of("check", r.check(), "status", r.status(), "detail", r.detail()))
                .toList());
        return new Draft(checks, preview);
    }
}
