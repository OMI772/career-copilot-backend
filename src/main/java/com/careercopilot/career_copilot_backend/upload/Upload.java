package com.careercopilot.career_copilot_backend.upload;

import java.time.Instant;

/**
 * Metadata about a stored file.
 *
 * @param kind       "resume" | "jd" (job description) | "learning_pdf" | anything else the UI sends
 * @param storageKey where the bytes are inside FileStorage
 * @param url        download link, filled in when the upload is returned to a client
 */
public record Upload(
        String id,
        String filename,
        String kind,
        String contentType,
        long size,
        String storageKey,
        String url,
        Instant createdAt) {

    public Upload withUrl(String newUrl) {
        return new Upload(id, filename, kind, contentType, size, storageKey, newUrl, createdAt);
    }
}
