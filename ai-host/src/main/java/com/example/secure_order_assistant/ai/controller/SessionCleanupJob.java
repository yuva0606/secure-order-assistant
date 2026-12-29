package com.example.secure_order_assistant.ai.controller;

import org.springframework.ai.session.SessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class SessionCleanupJob {
    private final SessionService sessionService;

    public SessionCleanupJob(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(cron = "0 0 2 * * *")
    public void deleteExpiredSessions() {
        int deleted = sessionService.deleteExpiredSessions(Instant.now());

        System.out.println(deleted + " expired sessions deleted.");
    }
}
