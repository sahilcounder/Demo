package com.reviewpilot.dto.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WebhookPayload {

    /**
     * The action that triggered the event:
     * "opened", "closed", "synchronize", "reopened", etc.
     */
    private String action;

    /**
     * Pull request number
     */
    private int number;

    /**
     * Pull request details
     */
    @JsonProperty("pull_request")
    private PullRequestInfo pullRequest;

    /**
     * Repository details
     */
    private RepositoryInfo repository;

    /**
     * The GitHub user who sent the request (installation or user)
     */
    private SenderInfo sender;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SenderInfo {
        private String login;
        private String type;
    }
}
