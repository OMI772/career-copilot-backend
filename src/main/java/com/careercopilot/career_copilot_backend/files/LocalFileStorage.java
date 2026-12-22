package com.careercopilot.career_copilot_backend.files;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Stores files under copilot.storage.upload-dir. Good for local development. */
@Component
@ConditionalOnProperty(name = "copilot.storage.files", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(CopilotProperties props) {
        this.root = Path.of(props.storage().uploadDir()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save " + key, e);
        }
    }

    @Override
    public byte[] read(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (NoSuchFileException e) {
            throw ApiException.notFound("File content missing");
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + key, e);
        }
    }

    @Override
    public Optional<String> presignedUrl(String key, String filename) {
        return Optional.empty();
    }

    /** Resolve a key inside the root folder and refuse "../" escapes. */
    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw ApiException.badRequest("Invalid file key");
        }
        return target;
    }
}
