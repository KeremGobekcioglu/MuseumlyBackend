package com.kg.museumly.backend.service;

import com.kg.museumly.backend.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

// Keeps refresh_tokens small. Security doesn't depend on it: rotate() checks every token itself.
@Component
public class SessionCleanup {

    private static final Logger log = LoggerFactory.getLogger(SessionCleanup.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    public SessionCleanup(RefreshTokenRepository refreshTokenRepository, Clock clock)
    {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }
    // Every day at 04:00 UTC. A missed run is fine: the next one deletes the same rows.
    @Scheduled(cron = "0 0 4 * * *", zone = "UTC")
    @Transactional
    public void deleteEndedSessions()
    {
        int deleted = refreshTokenRepository.deleteEndedSessions(clock.instant());
        log.info("Deleted {} refresh token rows of ended sessions", deleted);
    }
}
