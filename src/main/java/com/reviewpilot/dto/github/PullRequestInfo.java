package com.reviewpilot.dto.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PullRequestInfo {

    private int number;
    private String title;
    private String state;
    private String body;

    @JsonProperty("html_url")
    private String htmlUrl;

    @JsonProperty("diff_url")
    private String diffUrl;

    @JsonProperty("changed_files")
    private int changedFiles;

    private int additions;
    private int deletions;

    private UserInfo user;
    private BranchRef head;
    private BranchRef base;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class UserInfo {
        private String login;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BranchRef {
        private String ref;
        private String sha;
    }
}
