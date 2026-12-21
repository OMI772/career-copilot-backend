package com.careercopilot.career_copilot_backend.upload;

import com.careercopilot.career_copilot_backend.config.CurrentUser;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class UploadController {

    private final UploadService uploads;
    private final CurrentUser user;

    public UploadController(UploadService uploads, CurrentUser user) {
        this.uploads = uploads;
        this.user = user;
    }

    /**
     * POST /uploads (multipart/form-data) with fields: file, kind, session_id (optional).
     * Returns the Upload metadata; the frontend then sends its id in attachment_ids.
     */
    @PostMapping(path = "/uploads", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Upload upload(@RequestParam("file") MultipartFile file,
                         @RequestParam("kind") String kind,
                         @RequestParam(name = "session_id", required = false) String sessionId) {
        return uploads.store(user.id(), file, kind);
    }

    @GetMapping("/uploads/{id}")
    public Upload get(@PathVariable String id) {
        return uploads.get(user.id(), id);
    }

    /** The file itself. Served inline so PDFs open in the browser. */
    @GetMapping("/uploads/{id}/content")
    public ResponseEntity<byte[]> content(@PathVariable String id) {
        Upload upload = uploads.get(user.id(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(upload.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(upload.filename()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(uploads.content(upload));
    }
}
