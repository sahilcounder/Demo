package com.reviewpilot.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class DiffChunkerService {

    @Value("${review.max-diff-chars:60000}")
    private int maxDiffChars;

    @Value("${review.skip-files:*.lock,*.min.js,package-lock.json,*.svg,yarn.lock}")
    private String skipFilesConfig;

    public List<String> chunk(String rawDiff) {
        if (rawDiff == null || rawDiff.isBlank()) return List.of();

        List<String> sections = splitByFile(rawDiff);
        List<String> filtered = sections.stream()
                .filter(s -> !shouldSkip(s))
                .toList();

        if (filtered.isEmpty()) return List.of();

        return buildChunks(filtered);
    }

    private List<String> splitByFile(String rawDiff) {
        List<String> sections = new ArrayList<>();
        String[] lines = rawDiff.split("\n");
        StringBuilder current = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith("diff --git ") && !current.isEmpty()) {
                sections.add(current.toString());
                current = new StringBuilder();
            }
            current.append(line).append("\n");
        }
        if (!current.isEmpty()) sections.add(current.toString());

        return sections;
    }

    private boolean shouldSkip(String section) {
        String filename = extractFilename(section);
        if (filename == null) return false;

        for (String pattern : skipFilesConfig.split(",")) {
            pattern = pattern.trim();
            if (pattern.isEmpty()) continue;

            if (pattern.startsWith("*.")) {
                if (filename.endsWith(pattern.substring(1))) return true;
            } else {
                if (filename.equalsIgnoreCase(pattern) || filename.endsWith("/" + pattern)) return true;
            }
        }
        return false;
    }

    private String extractFilename(String section) {
        int firstNewline = section.indexOf('\n');
        String header = firstNewline >= 0 ? section.substring(0, firstNewline) : section;

        int bIndex = header.lastIndexOf(" b/");
        if (bIndex >= 0) return header.substring(bIndex + 3).trim();

        int aIndex = header.indexOf(" a/");
        if (aIndex >= 0) {
            String rest = header.substring(aIndex + 3);
            int space = rest.indexOf(' ');
            return space >= 0 ? rest.substring(0, space) : rest;
        }
        return null;
    }

    private List<String> buildChunks(List<String> sections) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String section : sections) {
            String toAdd = section.length() > maxDiffChars
                    ? section.substring(0, maxDiffChars) + "\n... [truncated] ...\n"
                    : section;

            if (!current.isEmpty() && current.length() + toAdd.length() > maxDiffChars) {
                chunks.add(current.toString());
                current = new StringBuilder();
            }
            current.append(toAdd);
        }

        if (!current.isEmpty()) chunks.add(current.toString());
        return chunks;
    }
}
