package com.tripmeter.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.metrics.TripMeterMetrics;
import com.tripmeter.common.outbox.Outbox;
import com.tripmeter.common.outbox.OutboxRepository;
import com.tripmeter.document.DocumentReminderService;
import com.tripmeter.earnings.EarningsEngine;
import com.tripmeter.loan.EmiPaymentRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The three background jobs this project needs, each callable either from
 * {@code jobs.JobsController} (the free-tier external pinger's HTTP trigger -
 * Render's free tier has no built-in cron and spins down on idle, so an
 * outside service like a scheduled GitHub Action or cron-job.org has to wake
 * this app up and ask it to run its own jobs) or from {@code jobs.ScheduledJobs}'
 * {@code @Scheduled} methods, for an instance that happens to stay warm.
 * {@code @SchedulerLock} lives on these methods specifically (not on the
 * {@code @Scheduled} wrappers) so both trigger paths share the same lock -
 * calling this bean's methods always goes through its Spring proxy, so the
 * lock applies the same way regardless of caller.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobRunner {

    private static final int OUTBOX_BATCH_SIZE = 100;
    private static final int MAX_OUTBOX_ATTEMPTS = 5;

    private final DocumentReminderService documentReminderService;
    private final EmiPaymentRepository emiPaymentRepository;
    private final OutboxRepository outboxRepository;
    private final EarningsEngine earningsEngine;
    private final ObjectMapper objectMapper;
    private final TripMeterMetrics metrics;

    // @SchedulerLock's AOP interceptor can't wrap a primitive return type (it has
    // no "lock not acquired" value to hand back), so these return the boxed type.
    //
    // lockAtLeastFor is deliberately near-zero, not a throttle: these jobs are
    // each independently idempotent (a covered reminder window, an already-LATE
    // installment, an already-processed outbox row all no-op on their own), so
    // nothing here needs lock-based rate limiting. lockAtLeastFor exists purely
    // as clock-skew protection against a lock looking released on one node
    // before another node's clock agrees it started - a real (if small) risk
    // worth guarding even on what's normally a single free-tier instance,
    // never a reason to make an on-demand HTTP trigger silently skip a run
    // that arrives a few seconds after the last one.
    @SchedulerLock(name = "document-reminders", lockAtMostFor = "PT5M", lockAtLeastFor = "PT0S")
    @Transactional
    public Integer runDocumentReminders() {
        return documentReminderService.sendDueReminders();
    }

    @SchedulerLock(name = "emi-overdue-sweep", lockAtMostFor = "PT5M", lockAtLeastFor = "PT0S")
    @Transactional
    public Integer runEmiOverdueSweep() {
        return emiPaymentRepository.markOverdueAsLate(IndiaTime.today());
    }

    @SchedulerLock(name = "outbox-drain", lockAtMostFor = "PT2M", lockAtLeastFor = "PT0S")
    public OutboxDrainResult runOutboxDrain() {
        List<Outbox> pending = outboxRepository.findByProcessedAtIsNullAndDeadLetteredAtIsNullOrderByCreatedAtAsc(
                PageRequest.of(0, OUTBOX_BATCH_SIZE));

        int processed = 0;
        int deadLettered = 0;
        for (Outbox entry : pending) {
            metrics.recordOutboxLag(Duration.between(entry.getCreatedAt(), Instant.now()));
            if (processOutboxEntry(entry)) {
                processed++;
            } else if (entry.getDeadLetteredAt() != null) {
                deadLettered++;
                metrics.incrementOutboxDeadLettered();
            }
        }
        return new OutboxDrainResult(processed, deadLettered);
    }

    record OutboxDrainResult(int processed, int deadLettered) {
    }

    private boolean processOutboxEntry(Outbox entry) {
        if (!"SUMMARY_RECOMPUTE_REQUESTED".equals(entry.getEventType())) {
            log.warn("Outbox entry {} has unknown event type {}, dead-lettering", entry.getId(), entry.getEventType());
            entry.setDeadLetteredAt(Instant.now());
            outboxRepository.save(entry);
            return false;
        }

        try {
            OutboxSummaryRecomputePayload payload =
                    objectMapper.readValue(entry.getPayload(), OutboxSummaryRecomputePayload.class);
            try {
                earningsEngine.computeDailySummary(payload.riderId(), payload.vehicleId(), payload.summaryDate());
            } catch (BusinessException e) {
                if (e.getErrorCode() != ErrorCode.NOT_FOUND) {
                    throw e;
                }
                // No active shifts left on this vehicle/date (e.g. the shift that
                // triggered this event was later deleted) - nothing to summarize,
                // which is a legitimate outcome here, not a failure to retry.
            }
            entry.setProcessedAt(Instant.now());
            outboxRepository.save(entry);
            return true;
        } catch (Exception e) {
            entry.setAttempts(entry.getAttempts() + 1);
            if (entry.getAttempts() >= MAX_OUTBOX_ATTEMPTS) {
                entry.setDeadLetteredAt(Instant.now());
                log.error("Outbox entry {} dead-lettered after {} attempts", entry.getId(), entry.getAttempts(), e);
            } else {
                log.warn("Outbox entry {} failed on attempt {}, will retry", entry.getId(), entry.getAttempts(), e);
            }
            outboxRepository.save(entry);
            return false;
        }
    }
}
