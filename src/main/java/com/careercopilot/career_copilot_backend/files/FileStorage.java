package com.careercopilot.career_copilot_backend.files;

import java.util.Optional;

/**
 * Where file bytes live (uploaded resumes, generated PDFs). Two adapters:
 * LocalFileStorage (a folder, default) and S3FileStorage (copilot.storage.files=s3).
 * Metadata (name, kind, size) is stored separately by UploadRepository.
 */
public interface FileStorage {

    void put(String key, byte[] bytes, String contentType);

    byte[] read(String key);

    /** A time-limited direct download link, if the storage supports it (S3 does, a folder does not). */
    Optional<String> presignedUrl(String key, String filename);
}
