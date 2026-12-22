package com.careercopilot.career_copilot_backend.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Parses a text/event-stream body ("event: x\ndata: {...}\n\n") into (name, data) pairs for assertions. */
public final class SseEvents {

    public record Event(String name, Map<String, Object> data) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private SseEvents() {
    }

    public static List<Event> parse(String body) {
        List<Event> events = new ArrayList<>();
        String name = null;
        for (String line : body.split("\n")) {
            if (line.startsWith("event:")) {
                name = line.substring(6).trim();
            } else if (line.startsWith("data:")) {
                events.add(new Event(name, JSON.readValue(line.substring(5).trim(),
                        new TypeReference<Map<String, Object>>() {
                        })));
            }
        }
        return events;
    }

    public static List<String> names(List<Event> events) {
        return events.stream().map(Event::name).toList();
    }

    public static Event first(List<Event> events, String name) {
        return events.stream().filter(e -> name.equals(e.name())).findFirst()
                .orElseThrow(() -> new AssertionError("No " + name + " event in " + names(events)));
    }
}
