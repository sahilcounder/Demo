package com.reviewpilot.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reviewpilot.dto.github.WebhookPayload;
import com.reviewpilot.service.ReviewService;
import com.reviewpilot.service.SignatureVerifierService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/webhook")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private static final Set<String> REVIEWABLE_ACTIONS = Set.of("opened", "synchronize", "reopened");

    private final ReviewService reviewService;
    private final SignatureVerifierService signatureVerifier;
    private final ObjectMapper objectMapper;

    @PostMapping("/github")
    public ResponseEntity<String> handleGitHubWebhook(
            @RequestHeader("X-GitHub-Event") String event,
            @RequestHeader("X-Hub-Signature-256") String signature,
            @RequestBody String rawBody) {

        if (!"pull_request".equals(event)) {
            return ResponseEntity.ok("ignored");
        }

        if (!signatureVerifier.verify(rawBody, signature)) {
            log.warn("webhook signature check failed");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("invalid signature");
        }

        WebhookPayload payload;
        try {
            payload = objectMapper.readValue(rawBody, WebhookPayload.class);
        } catch (Exception e) {
            log.error("failed to parse webhook payload", e);
            return ResponseEntity.ok("parse error");
        }

        String action = payload.getAction();
        log.info("PR event: action={}, repo={}, pr#{}",
                action,
                payload.getRepository() != null ? payload.getRepository().getFullName() : "unknown",
                payload.getNumber());

        if (!REVIEWABLE_ACTIONS.contains(action)) {
            return ResponseEntity.ok("ignored");
        }

        reviewService.reviewAsync(payload);
        return ResponseEntity.ok("review queued");
    }
}
