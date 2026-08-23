package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.email.EmailSender;
import com.tripmeter.rider.RiderProfileQueryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentReminderServiceTest {

    @Mock
    private RiderDocumentRepository riderDocumentRepository;

    @Mock
    private RiderProfileQueryService riderProfileQueryService;

    @Mock
    private EmailSender emailSender;

    private DocumentReminderService reminderService;

    @BeforeEach
    void setUp() {
        reminderService = new DocumentReminderService(riderDocumentRepository, riderProfileQueryService, emailSender);
        lenient().when(riderProfileQueryService.getEmail(any())).thenReturn("rider@example.com");
        lenient().when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(EmailSender.SendResult.SENT);
    }

    private RiderDocument documentExpiringIn(long days, Instant reminderSentAt) {
        RiderDocument document = new RiderDocument();
        document.setId(UUID.randomUUID());
        document.setRiderId(UUID.randomUUID());
        document.setDocType(com.tripmeter.document.DocType.INSURANCE);
        document.setTitle("Insurance policy");
        document.setExpiryDate(IndiaTime.today().plusDays(days));
        document.setReminderSentAt(reminderSentAt);
        return document;
    }

    @Test
    void firesTheThirtyDayWindowWhenFirstReached() {
        RiderDocument document = documentExpiringIn(30, null);
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isEqualTo(1);
        assertThat(document.getReminderSentAt()).isNotNull();
    }

    @Test
    void doesNotFireBeforeAnyWindowIsReached() {
        RiderDocument document = documentExpiringIn(45, null);
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isZero();
    }

    @Test
    void doesNotDoubleSendForAWindowAlreadyCovered() {
        // Already sent on the day the 15-day window opened; the 15-day window is done.
        RiderDocument document = documentExpiringIn(15, IndiaTime.startOfDay(IndiaTime.today()));
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isZero();
    }

    @Test
    void firesTheNextWindowAfterAPreviousOneWasAlreadySent() {
        // 30-day reminder went out 15 days ago; now only 15 days remain, a new window opened.
        RiderDocument document = documentExpiringIn(15, IndiaTime.startOfDay(IndiaTime.today().minusDays(15)));
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isEqualTo(1);
    }

    @Test
    void firesOnTheExpiryDayItself() {
        RiderDocument document = documentExpiringIn(0, IndiaTime.startOfDay(IndiaTime.today().minusDays(1)));
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isEqualTo(1);
    }

    @Test
    void stopsFiringAfterTheExpiryDayWindowIsCovered() {
        RiderDocument document = documentExpiringIn(-3, IndiaTime.startOfDay(IndiaTime.today().minusDays(3)));
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isZero();
    }

    @Test
    void rerunningImmediatelyNeverDoubleSends() {
        RiderDocument document = documentExpiringIn(7, null);
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));

        int first = reminderService.sendDueReminders();
        int second = reminderService.sendDueReminders();

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
        verify(riderDocumentRepository, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void windowStillCountsAsCoveredWhenNoMailProviderIsConfigured() {
        RiderDocument document = documentExpiringIn(7, null);
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));
        when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(EmailSender.SendResult.NOT_CONFIGURED);

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isEqualTo(1);
        assertThat(document.getReminderSentAt()).isNotNull();
    }

    @Test
    void aFailedSendLeavesTheWindowUncoveredForTheNextRun() {
        RiderDocument document = documentExpiringIn(7, null);
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));
        when(emailSender.send(anyString(), anyString(), anyString())).thenReturn(EmailSender.SendResult.FAILED);

        int sent = reminderService.sendDueReminders();

        assertThat(sent).isZero();
        assertThat(document.getReminderSentAt()).isNull();
        verify(riderDocumentRepository, never()).save(any());
    }

    @Test
    void realEmailSendUsesTheRiderSResolvedAddress() {
        RiderDocument document = documentExpiringIn(1, null);
        document.setRiderId(UUID.randomUUID());
        when(riderDocumentRepository.findByExpiryDateIsNotNull()).thenReturn(List.of(document));
        when(riderProfileQueryService.getEmail(document.getRiderId())).thenReturn("someone@example.com");

        reminderService.sendDueReminders();

        verify(emailSender).send(
                org.mockito.ArgumentMatchers.eq("someone@example.com"), anyString(), anyString());
    }
}
