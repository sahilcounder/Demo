package com.reviewpilot.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@Slf4j
public class AsyncConfig {

    /**
     * Custom thread pool for @Async review tasks.
     *
     * Core pool: 2 threads  — handles normal load (a few PRs at a time)
     * Max pool:  10 threads — handles spikes (e.g., mass PR updates)
     * Queue:     50         — buffer before rejecting
     *
     * Each review task does:
     *   - One blocking HTTP call to GitHub (fetch diff)
     *   - One blocking HTTP call to Gemini (AI review, can take 10-30s)
     *   - One blocking HTTP call to GitHub (post comment)
     *
     * For Render free tier (512 MB RAM, 0.1 CPU): 2-5 concurrent reviews is safe.
     */
    @Bean(name = "reviewTaskExecutor")
    public Executor reviewTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("review-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();

        log.info("ReviewPilot async thread pool initialized: core=2, max=10, queue=50");
        return executor;
    }
}
