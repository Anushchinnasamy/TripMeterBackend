package com.tripmeter.document;

import com.tripmeter.common.IndiaTime;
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
 * next call instead of skipping the window entirely.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentReminderService {

    private static final List<Integer> REMINDER_WINDOWS_DAYS = List.of(30, 15, 7, 1, 0);

    private final RiderDocumentRepository riderDocumentRepository;

    @Transactional
    public int sendDueReminders() {
        LocalDate today = IndiaTime.today();
        Instant now = Instant.now();
        int sentCount = 0;

        for (RiderDocument document : riderDocumentRepository.findByExpiryDateIsNotNull()) {
            Optional<Integer> windowToFire = mostUrgentUncoveredWindow(document, today);
            if (windowToFire.isPresent()) {
                // Phase 13/16 wires a real email provider (Brevo/Resend); until then this
                // is the honest placeholder - never claim a reminder was emailed when it wasn't.
                log.info("Document {} expiry reminder due (window: {} days, expires {})",
                        document.getId(), windowToFire.get(), document.getExpiryDate());
                document.setReminderSentAt(now);
                riderDocumentRepository.save(document);
                sentCount++;
            }
        }
        return sentCount;
    }

    private static Optional<Integer> mostUrgentUncoveredWindow(RiderDocument document, LocalDate today) {
        return REMINDER_WINDOWS_DAYS.stream()
                .filter(windowDays -> !today.isBefore(document.getExpiryDate().minusDays(windowDays)))
                .filter(windowDays -> document.getReminderSentAt() == null
                        || IndiaTime.toDate(document.getReminderSentAt()).isBefore(document.getExpiryDate().minusDays(windowDays)))
                .min(Integer::compareTo);
    }
}
