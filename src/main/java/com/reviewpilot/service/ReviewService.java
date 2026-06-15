package com.reviewpilot.service;

import com.reviewpilot.client.GeminiClient;
import com.reviewpilot.client.GitHubClient;
import com.reviewpilot.dto.ReviewResult;
import com.reviewpilot.dto.github.WebhookPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReviewService {

    private final GitHubClient gitHubClient;
    private final GeminiClient geminiClient;
    private final DiffChunkerService diffChunker;

    @Async("reviewTaskExecutor")
    public void reviewAsync(WebhookPayload payload) {
        String owner = payload.getRepository().getOwner().getLogin();
        String repo = payload.getRepository().getName();
        int prNumber = payload.getNumber();
        String prTitle = payload.getPullRequest() != null
                ? payload.getPullRequest().getTitle()
                : "Pull Request #" + prNumber;

        log.info("starting review: {}/{}#{}", owner, repo, prNumber);

        try {
            String rawDiff = gitHubClient.fetchDiff(owner, repo, prNumber);
            if (rawDiff == null || rawDiff.isBlank()) {
                gitHubClient.postComment(owner, repo, prNumber,
                        "**ReviewPilot**: No diff found for this PR.");
                return;
            }

            List<String> chunks = diffChunker.chunk(rawDiff);
            if (chunks.isEmpty()) {
                gitHubClient.postComment(owner, repo, prNumber,
                        "**ReviewPilot**: Only skipped files in this PR (lockfiles, minified assets).");
                return;
            }

            log.info("diff split into {} chunk(s)", chunks.size());

            ReviewResult merged = new ReviewResult();
            merged.setIssues(new ArrayList<>());
            merged.setSuggestions(new ArrayList<>());
            int totalScore = 0;

            for (int i = 0; i < chunks.size(); i++) {
                log.debug("sending chunk {}/{} to gemini", i + 1, chunks.size());
                ReviewResult chunk = geminiClient.review(chunks.get(i), prTitle);
                if (chunk != null) {
                    totalScore += chunk.getScore();
                    if (chunk.getIssues() != null) merged.getIssues().addAll(chunk.getIssues());
                    if (chunk.getSuggestions() != null) merged.getSuggestions().addAll(chunk.getSuggestions());
                    if (merged.getSummary() == null && chunk.getSummary() != null) merged.setSummary(chunk.getSummary());
                    if (merged.getVerdict() == null && chunk.getVerdict() != null) merged.setVerdict(chunk.getVerdict());
                }
            }

            merged.setScore(totalScore / chunks.size());

            String comment = formatComment(merged, chunks.size());
            gitHubClient.postComment(owner, repo, prNumber, comment);

            log.info("review posted for {}/{}#{} score={}/10 verdict={}",
                    owner, repo, prNumber, merged.getScore(), merged.getVerdict());

        } catch (Exception e) {
            log.error("review failed for {}/{}#{}", owner, repo, prNumber, e);
            try {
                gitHubClient.postComment(owner, repo, prNumber,
                        "**ReviewPilot**: Review failed — " + e.getMessage());
            } catch (Exception ignored) {}
        }
    }

    private String formatComment(ReviewResult result, int chunkCount) {
        StringBuilder sb = new StringBuilder();

        sb.append("## ReviewPilot AI Review\n\n");

        int score = result.getScore();
        String scoreEmoji = score >= 8 ? "🟢" : score >= 5 ? "🟡" : "🔴";
        sb.append(String.format("**Score: %s %d/10**\n\n", scoreEmoji, score));

        if (chunkCount > 1) {
            sb.append(String.format("*Large PR, reviewed in %d parts.*\n\n", chunkCount));
        }

        if (result.getSummary() != null && !result.getSummary().isBlank()) {
            sb.append("### Summary\n").append(result.getSummary()).append("\n\n");
        }

        if (result.getIssues() != null && !result.getIssues().isEmpty()) {
            sb.append("### Issues\n");
            for (ReviewResult.Issue issue : result.getIssues()) {
                String emoji = switch (issue.getSeverity().toUpperCase()) {
                    case "HIGH" -> "🔴";
                    case "MEDIUM" -> "🟡";
                    default -> "🔵";
                };
                sb.append(String.format("- %s **[%s]** `%s:%s` — %s\n  > Fix: %s\n",
                        emoji,
                        issue.getSeverity(),
                        issue.getFile() != null ? issue.getFile() : "unknown",
                        issue.getLine() != null ? issue.getLine() : "?",
                        issue.getProblem(),
                        issue.getFix()));
            }
            sb.append("\n");
        } else {
            sb.append("### No Issues Found\n\n");
        }

        if (result.getSuggestions() != null && !result.getSuggestions().isEmpty()) {
            sb.append("### Suggestions\n");
            for (String s : result.getSuggestions()) {
                sb.append("- ").append(s).append("\n");
            }
            sb.append("\n");
        }

        String verdict = result.getVerdict() != null ? result.getVerdict() : "comment";
        String verdictText = switch (verdict.toLowerCase()) {
            case "approve" -> "Verdict: Approved";
            case "request_changes" -> "Verdict: Request Changes";
            default -> "Verdict: Comment";
        };
        sb.append("---\n").append(verdictText).append("\n");

        return sb.toString();
    }
}
