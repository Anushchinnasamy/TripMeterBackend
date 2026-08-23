package com.tripmeter.document;

import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.email.EmailSender;
import com.tripmeter.rider.RiderProfileQueryService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fires the 30/15/7/1-day-before and expiry-day reminder windows. Built here
 * as a plain service method; the {@code document-reminders} job that calls
 * it on a schedule is Phase 13's concern (Render's free tier can't run a
 * background worker, so nothing here assumes it runs on any particular
 * cadence - it must be safe to call once a minute or once a week).
 *
 * <p>Idempotent by construction: a window is "covered" once
 * {@code reminder_sent_at} falls on or after that window's trigger date, so
 * re-running never double-sends, and a missed run just catches up on the
 * next call instead of skipping the window entirely. That idempotency is
 * also what makes a real email provider safe to wire in here:
 * {@code reminder_sent_at} is only advanced when the send actually went
 * through (or {@link EmailSender.SendResult#NOT_CONFIGURED}, an accepted
 * deployment state, not a failure) - a transient {@code FAILED} send leaves
 * the window uncovered so the very next job run retries it, rather than
 * silently losing the reminder.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentReminderService {

    private static final List<Integer> REMINDER_WINDOWS_DAYS = List.of(30, 15, 7, 1, 0);

    private final RiderDocumentRepository riderDocumentRepository;
    private final RiderProfileQueryService riderProfileQueryService;
    private final EmailSender emailSender;

    @Transactional
    public int sendDueReminders() {
        LocalDate today = IndiaTime.today();
        Instant now = Instant.now();
        int sentCount = 0;

        for (RiderDocument document : riderDocumentRepository.findByExpiryDateIsNotNull()) {
            Optional<Integer> windowToFire = mostUrgentUncoveredWindow(document, today);
            if (windowToFire.isEmpty()) {
                continue;
            }

            EmailSender.SendResult result = notifyRider(document, windowToFire.get());
            if (result == EmailSender.SendResult.FAILED) {
                log.warn("Document {} reminder email failed, will retry on next run", document.getId());
                continue;
            }

            document.setReminderSentAt(now);
            riderDocumentRepository.save(document);
            sentCount++;
        }
        return sentCount;
    }

    private EmailSender.SendResult notifyRider(RiderDocument document, int windowDays) {
        String toAddress = riderProfileQueryService.getEmail(document.getRiderId());
        if (toAddress == null) {
            // Rider row is gone (or somehow never existed) - nothing to email, but this
            // reminder is still "covered": there's no rider left to keep retrying it for.
            log.warn("Document {} has no resolvable rider {}, marking covered without sending",
                    document.getId(), document.getRiderId());
            return EmailSender.SendResult.NOT_CONFIGURED;
        }

        String subject = windowDays == 0
                ? "Your %s expires today".formatted(document.getDocType())
                : "Your %s expires in %d day%s".formatted(document.getDocType(), windowDays, windowDays == 1 ? "" : "s");
        String body = ("<p>Your document <strong>%s</strong> (%s) expires on %s.</p>"
                + "<p>Renew it and upload the new copy in Trip Meter to keep your papers current.</p>")
                .formatted(document.getTitle(), document.getDocType(), document.getExpiryDate());

        EmailSender.SendResult result = emailSender.send(toAddress, subject, body);
        if (result == EmailSender.SendResult.NOT_CONFIGURED) {
            log.info("Document {} expiry reminder due (window: {} days, expires {}) - no mail provider configured",
                    document.getId(), windowDays, document.getExpiryDate());
        }
        return result;
    }

    private static Optional<Integer> mostUrgentUncoveredWindow(RiderDocument document, LocalDate today) {
        return REMINDER_WINDOWS_DAYS.stream()
                .filter(windowDays -> !today.isBefore(document.getExpiryDate().minusDays(windowDays)))
                .filter(windowDays -> document.getReminderSentAt() == null
                        || IndiaTime.toDate(document.getReminderSentAt()).isBefore(document.getExpiryDate().minusDays(windowDays)))
                .min(Integer::compareTo);
    }
}
