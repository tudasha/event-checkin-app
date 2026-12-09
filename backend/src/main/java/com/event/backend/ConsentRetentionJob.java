package com.event.backend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Deletes consent records older than the retention period stated in the website's Privacy
 * Policy (default 3 years: long enough to prove a consent given up to 12 months earlier, plus
 * the time a complaint could reasonably take). Runs daily and once shortly after startup —
 * the Render free instance sleeps a lot, so a single daily cron alone could be skipped.
 */
@Component
public class ConsentRetentionJob {

    @Autowired
    private ConsentRecordRepository repository;

    @Value("${app.consent.retention-days:1095}")
    private long retentionDays;

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "P1D")
    public void deleteExpired() {
        int deleted = repository.deleteOlderThan(Instant.now().minus(retentionDays, ChronoUnit.DAYS));
        if (deleted > 0) {
            System.out.println("Consent retention: deleted " + deleted + " record(s) older than " + retentionDays + " days");
        }
    }
}
