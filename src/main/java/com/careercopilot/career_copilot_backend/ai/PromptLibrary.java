package com.careercopilot.career_copilot_backend.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * System prompts live in src/main/resources/prompts/*.md, not in Java strings,
 * so they are easy to read, diff and tune without touching code.
 */
@Component
public class PromptLibrary {

    private final ResourceLoader resources;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public PromptLibrary(ResourceLoader resources) {
        this.resources = resources;
    }

    /** @param name file name without ".md", e.g. "resume" */
    public String get(String name) {
        return cache.computeIfAbsent(name, n -> {
            try (var in = resources.getResource("classpath:prompts/" + n + ".md").getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("Missing prompt prompts/" + n + ".md", e);
            }
        });
    }
}
