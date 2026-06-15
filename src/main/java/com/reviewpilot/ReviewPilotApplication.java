package com.reviewpilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ReviewPilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReviewPilotApplication.class, args);
    }
}
