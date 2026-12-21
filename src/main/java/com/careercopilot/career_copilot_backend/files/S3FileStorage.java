package com.careercopilot.career_copilot_backend.files;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.time.Duration;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Stores files in an S3 bucket. Downloads use presigned URLs: a link signed by
 * our task role that works for 15 minutes, so the bucket itself stays private.
 */
@Component
@ConditionalOnProperty(name = "copilot.storage.files", havingValue = "s3")
public class S3FileStorage implements FileStorage {

    private static final Duration LINK_LIFETIME = Duration.ofMinutes(15);

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    public S3FileStorage(S3Client s3, S3Presigner presigner, CopilotProperties props) {
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = props.storage().bucket();
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        s3.putObject(r -> r.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(bytes));
    }

    @Override
    public byte[] read(String key) {
        try {
            return s3.getObjectAsBytes(r -> r.bucket(bucket).key(key)).asByteArray();
        } catch (NoSuchKeyException e) {
            throw ApiException.notFound("File content missing");
        }
    }

    @Override
    public Optional<String> presignedUrl(String key, String filename) {
        String url = presigner.presignGetObject(p -> p
                        .signatureDuration(LINK_LIFETIME)
                        .getObjectRequest(g -> g.bucket(bucket).key(key)
                                .responseContentDisposition("inline; filename=\"" + filename + "\"")))
                .url().toString();
        return Optional.of(url);
    }
}
