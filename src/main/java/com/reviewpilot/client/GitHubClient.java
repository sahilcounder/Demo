package com.reviewpilot.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

@Component
@Slf4j
public class GitHubClient {

    private final WebClient webClient;

    public GitHubClient(@Value("${github.api-url}") String apiUrl,
                        @Value("${github.token}") String token) {
        this.webClient = WebClient.builder()
                .baseUrl(apiUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    public String fetchDiff(String owner, String repo, int prNumber) {
        log.debug("fetching diff for {}/{}#{}", owner, repo, prNumber);
        try {
            return webClient.get()
                    .uri("/repos/{owner}/{repo}/pulls/{prNumber}", owner, repo, prNumber)
                    .header(HttpHeaders.ACCEPT, "application/vnd.github.diff")
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, r -> r.createException())
                    .onStatus(HttpStatusCode::is5xxServerError, r -> r.createException())
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            log.error("failed to fetch diff: {}", e.getMessage());
            throw new RuntimeException("failed to fetch PR diff: " + e.getMessage(), e);
        }
    }

    public void postComment(String owner, String repo, int prNumber, String body) {
        log.debug("posting comment to {}/{}#{}", owner, repo, prNumber);
        try {
            webClient.post()
                    .uri("/repos/{owner}/{repo}/issues/{prNumber}/comments", owner, repo, prNumber)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("body", body))
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, r -> r.createException())
                    .onStatus(HttpStatusCode::is5xxServerError, r -> r.createException())
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            log.error("failed to post comment: {}", e.getMessage());
            throw new RuntimeException("failed to post comment: " + e.getMessage(), e);
        }
    }
}
