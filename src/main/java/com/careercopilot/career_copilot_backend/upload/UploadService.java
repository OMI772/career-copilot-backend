package com.careercopilot.career_copilot_backend.upload;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.common.Ids;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import com.careercopilot.career_copilot_backend.files.FileStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Upload use cases: store a file, look uploads up, give out download links.
 * It combines two ports, FileStorage (bytes) and UploadRepository (metadata),
 * so controllers and agents never deal with either directly.
 */
@Service
public class UploadService {

    /** File types the agents can read. Anything else is refused up front. */
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf", "text/plain", "text/markdown",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final FileStorage files;
    private final UploadRepository uploads;
    private final String publicBaseUrl;

    public UploadService(FileStorage files, UploadRepository uploads, CopilotProperties props) {
        this.files = files;
        this.uploads = uploads;
        this.publicBaseUrl = props.publicBaseUrl().replaceAll("/+$", "");
    }

    public Upload store(String userId, MultipartFile file, String kind) {
        if (file.isEmpty()) {
            throw ApiException.badRequest("File is empty");
        }
        if (kind == null || kind.isBlank()) {
            throw ApiException.badRequest("kind is required");
        }
        String contentType = Objects.requireNonNullElse(file.getContentType(), "application/octet-stream");
        if (!ALLOWED_TYPES.contains(contentType)) {
            throw ApiException.badRequest("Unsupported file type " + contentType
                    + "; upload a PDF, DOCX or text file");
        }
        try {
            return storeBytes(userId, file.getOriginalFilename(), kind.trim(), contentType, file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read upload", e);
        }
    }

    /** Save bytes produced by the backend itself, e.g. a generated learning PDF. */
    public Upload storeBytes(String userId, String originalName, String kind, String contentType, byte[] bytes) {
        String id = Ids.next("upl");
        String filename = safeName(originalName);
        String key = "uploads/" + safeName(userId) + "/" + id + "/" + filename;
        files.put(key, bytes, contentType);
        Upload upload = new Upload(id, filename, kind, contentType, bytes.length, key, null, Instant.now());
        uploads.create(userId, upload);
        return withLink(upload);
    }

    public Upload get(String userId, String id) {
        return withLink(uploads.get(userId, id));
    }

    /** Look up attachments by id; unknown ids are skipped, like the frontend mock does. */
    public List<Upload> findAll(String userId, List<String> ids) {
        if (ids == null) {
            return List.of();
        }
        return ids.stream().distinct()
                .map(id -> uploads.find(userId, id))
                .flatMap(Optional::stream)
                .map(this::withLink)
                .toList();
    }

    public Optional<Upload> latest(String userId, String kind) {
        return uploads.latest(userId, kind).map(this::withLink);
    }

    public byte[] content(Upload upload) {
        return files.read(upload.storageKey());
    }

    /** S3: a presigned link straight to the bucket. Local: our own /content endpoint. */
    private Upload withLink(Upload u) {
        String url = files.presignedUrl(u.storageKey(), u.filename())
                .orElse(publicBaseUrl + "/uploads/" + u.id() + "/content");
        return u.withUrl(url);
    }

    private static String safeName(String original) {
        String name = original == null ? "file" : Path.of(original.replace('\\', '/')).getFileName().toString();
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return name.isBlank() || name.startsWith(".") ? "file" + name : name;
    }
}
