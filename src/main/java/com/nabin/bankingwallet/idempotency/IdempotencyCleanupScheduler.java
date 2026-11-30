package com.nabin.bankingwallet.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Periodically purges stale idempotency keys.
 *
 * <p>Keys older than 30 days are deleted. IN_PROGRESS keys older than 1 hour
 * (likely abandoned) are also deleted so clients can retry.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyCleanupScheduler {

    private final IdempotencyRepository repository;

    // Cron Expression Breakdown
    //
    //0 0 3 * * *
    //│ │ │ │ │ └─ Day of week (0-7) (* = every day)
    //│ │ │ │ └──── Month (1-12) (* = every month)
    //│ │ │ └────── Day of month (1-31) (* = every day)
    //│ │ └──────── Hour (0-23) (3 = 3 AM)
    //│ └────────── Minute (0-59) (0 = top of hour)
    //└──────────── Second (0-59) (0 = top of minute)

    /**
     * Runs daily at 03:00 UTC. Deletes COMPLETED keys older than 30 days
     * and IN_PROGRESS keys older than 1 hour.
     */
    @Scheduled(cron = "0 0 3 * * *",
            zone = "UTC")
    @Transactional
    public void purgeCompletedKeys() {
        Instant thirtyDaysAgo = Instant
                .now()
                .minus(30, ChronoUnit.DAYS);
        // Purge old completed keys
        long completed = repository.deleteCompletedBefore(thirtyDaysAgo);
        if (completed > 0) {
            log.info("Idempotency purge: deleted {} completed",
                     completed);
        }
    }

    // Every 30 min
    @Scheduled(fixedDelayString = "${app.idempotency.cleanup.in-progress-delay-ms:1800000}")
    @Transactional
    public void purgeAbandonedKeys() {
        Instant oneHourAgo = Instant
                .now()
                .minus(1, ChronoUnit.HOURS);
        // Purge abandoned in-progress keys
        long inProgress = repository.deleteInProgressBefore(oneHourAgo);
        if (inProgress > 0) {
            log.info("Idempotency purge: deleted {} in-progress keys", inProgress);
        }
    }
}