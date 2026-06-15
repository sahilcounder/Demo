package com.reviewpilot.dto.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepositoryInfo {

    private long id;
    private String name;

    @JsonProperty("full_name")
    private String fullName;

    @JsonProperty("private")
    private boolean isPrivate;

    @JsonProperty("html_url")
    private String htmlUrl;

    private OwnerInfo owner;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OwnerInfo {
        private String login;
        private String type;
    }
}
