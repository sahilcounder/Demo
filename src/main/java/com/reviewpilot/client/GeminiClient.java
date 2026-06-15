package com.reviewpilot.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reviewpilot.dto.ReviewResult;
import com.reviewpilot.dto.gemini.GeminiRequest;
import com.reviewpilot.dto.gemini.GeminiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;

@Component
@Slf4j
public class GeminiClient {

    private static final String SYSTEM_PROMPT = """
            You are a senior software engineer performing a code review.
            You are strict but constructive. Focus on real problems, not nitpicks.
            Always respond ONLY with valid JSON — no markdown fences, no explanation text.
            """;

    private static final String USER_PROMPT_TEMPLATE = """
            Pull Request title: %s

            Here is the unified diff:
            %s

            Review this diff. Respond ONLY with valid JSON, no markdown fences:
            {
              "score": 1-10,
              "summary": "one-paragraph overview of the change",
              "issues": [
                {
                  "severity": "HIGH|MEDIUM|LOW",
                  "file": "path/File.java",
                  "line": "approximate line or hunk",
                  "problem": "what is wrong",
                  "fix": "how to fix it"
                }
              ],
              "suggestions": ["improvement 1", "improvement 2"],
              "verdict": "approve | request_changes | comment"
            }

            Rules:
            - HIGH = bugs, security issues, data loss risks
            - MEDIUM = error handling gaps, performance problems
            - LOW = naming, style, minor refactors
            - If the diff looks good, say so — do not invent issues.
            - score 8-10 -> approve, score 5-7 -> comment, score 1-4 -> request_changes
            """;

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String model;
    private final String apiKey;

    public GeminiClient(@Value("${gemini.api-url}") String apiUrl,
                        @Value("${gemini.api-key}") String apiKey,
                        @Value("${gemini.model}") String model,
                        ObjectMapper objectMapper) {
        this.model = model;
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder().baseUrl(apiUrl).build();
    }

    public ReviewResult review(String diff, String prTitle) {
        String prompt = SYSTEM_PROMPT + "\n\n" + String.format(USER_PROMPT_TEMPLATE, prTitle, diff);

        GeminiRequest request = GeminiRequest.builder()
                .contents(List.of(
                        GeminiRequest.Content.builder()
                                .parts(List.of(GeminiRequest.Part.builder().text(prompt).build()))
                                .build()
                ))
                .generationConfig(
                        GeminiRequest.GenerationConfig.builder()
                                .temperature(0.2)
                                .responseMimeType("application/json")
                                .build()
                )
                .build();

        try {
            GeminiResponse response = webClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/models/{model}:generateContent")
                            .queryParam("key", apiKey)
                            .build(model))
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .retrieve()
                    .onStatus(status -> status.value() == 429, res -> {
                        log.warn("gemini rate limited (429)");
                        return res.createException();
                    })
                    .onStatus(HttpStatusCode::is4xxClientError, res -> res.createException())
                    .onStatus(HttpStatusCode::is5xxServerError, res -> res.createException())
                    .bodyToMono(GeminiResponse.class)
                    .timeout(Duration.ofSeconds(60))
                    .block();

            if (response == null || response.getCandidates() == null || response.getCandidates().isEmpty()) {
                return fallbackResult("empty response from gemini");
            }

            String rawText = response.getCandidates().get(0).getContent().getParts().get(0).getText();
            return parseJson(rawText);

        } catch (Exception e) {
            log.error("gemini call failed: {}", e.getMessage());
            return fallbackResult("gemini error: " + e.getMessage());
        }
    }

    private ReviewResult parseJson(String rawText) {
        if (rawText == null || rawText.isBlank()) return fallbackResult("empty response");

        // gemini sometimes wraps in ```json ... ``` despite instructions
        String cleaned = rawText.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            int lastFence = cleaned.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                cleaned = cleaned.substring(firstNewline + 1, lastFence).trim();
            }
        }

        try {
            JsonNode node = objectMapper.readTree(cleaned);
            return objectMapper.treeToValue(node, ReviewResult.class);
        } catch (Exception e) {
            log.error("failed to parse gemini response: {}", e.getMessage());
            return fallbackResult("could not parse response");
        }
    }

    private ReviewResult fallbackResult(String message) {
        ReviewResult result = new ReviewResult();
        result.setScore(0);
        result.setSummary(message);
        result.setIssues(List.of());
        result.setSuggestions(List.of());
        result.setVerdict("comment");
        return result;
    }
}
