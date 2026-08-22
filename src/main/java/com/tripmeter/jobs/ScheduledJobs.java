package com.tripmeter.jobs;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * In-process cadence for an instance that happens to stay warm, on top of
 * the free-tier external pinger `POST /api/v1/jobs/run` handles ({@code JobsController}
 * calls the same {@code JobRunner} methods directly). Times are UTC (the
 * container's default zone) since cron doesn't carry a zone here - not
 * India-day-boundary-sensitive: document reminders and the EMI sweep both
 * read {@code IndiaTime.today()} internally regardless of when this fires,
 * so an off-by-a-few-hours trigger time never produces a wrong *day's*
 * result, only a slightly different time within that day.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledJobs {

    private final JobRunner jobRunner;

    @Scheduled(cron = "0 0 3 * * *")
    public void documentReminders() {
        // A null return means another trigger (the HTTP path, or another warm
        // instance) already held this job's ShedLock - nothing to log.
        Integer sent = jobRunner.runDocumentReminders();
        if (sent != null) {
            log.info("Scheduled document-reminders run sent {} reminder(s)", sent);
        }
    }

    @Scheduled(cron = "0 15 3 * * *")
    public void emiOverdueSweep() {
        Integer marked = jobRunner.runEmiOverdueSweep();
        if (marked != null) {
            log.info("Scheduled emi-overdue-sweep run marked {} installment(s) LATE", marked);
        }
    }

    @Scheduled(cron = "0 */5 * * * *")
    public void outboxDrain() {
        JobRunner.OutboxDrainResult result = jobRunner.runOutboxDrain();
        if (result != null && (result.processed() > 0 || result.deadLettered() > 0)) {
            log.info("Scheduled outbox-drain run processed {} and dead-lettered {}", result.processed(), result.deadLettered());
        }
    }
}
