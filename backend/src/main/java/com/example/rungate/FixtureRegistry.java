package com.example.rungate;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
class FixtureRegistry {
    record Entry(String id, String label, String description, String file) {}
    record Info(String fixtureId, String label, String description) {}
    private final List<Info> catalog = new ArrayList<>();

    List<Info> catalog() { return List.copyOf(catalog); }
    private final Map<String, ClassPathResource> pages = new LinkedHashMap<>();

    FixtureRegistry(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("fixtures/manifest.json").getInputStream()) {
            for (Entry entry : mapper.readValue(input, Entry[].class)) {
                if (!entry.id().matches("[a-z0-9_]+") || !entry.file().equals("pages/" + entry.id() + ".html")
                        || entry.label().isBlank() || entry.description().isBlank()) {
                    throw new IOException("Invalid fixture entry");
                }
                var page = new ClassPathResource("fixtures/" + entry.file());
                catalog.add(new Info(entry.id(), entry.label(), entry.description()));
                if (!page.isReadable() || pages.putIfAbsent(entry.id(), page) != null) {
                    throw new IOException("Missing or duplicate fixture");
                }
            }
        }
        require("baseline");
    }

    ClassPathResource get(String id) { return pages.get(id); }

    void require(String id) {
        if (!pages.containsKey(id)) throw new IllegalArgumentException("INVALID_REQUEST");
    }
}
