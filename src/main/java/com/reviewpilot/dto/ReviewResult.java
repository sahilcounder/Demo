package com.reviewpilot.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * The structured AI review result parsed from Gemini's JSON response.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewResult {

    /**
     * Overall code quality score: 1 (terrible) to 10 (excellent)
     */
    private int score;

    /**
     * One-paragraph summary of what the PR changes
     */
    private String summary;

    /**
     * List of specific issues found in the code
     */
    private List<Issue> issues;

    /**
     * General improvement suggestions (not bugs, just ideas)
     */
    private List<String> suggestions;

    /**
     * Overall verdict: "approve" | "request_changes" | "comment"
     */
    private String verdict;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Issue {

        /**
         * Severity level: HIGH, MEDIUM, or LOW
         */
        private String severity;

        /**
         * File path where the issue was found
         */
        private String file;

        /**
         * Approximate line number or hunk reference
         */
        private String line;

        /**
         * Description of what is wrong
         */
        private String problem;

        /**
         * Suggested fix for the issue
         */
        private String fix;
    }
}
