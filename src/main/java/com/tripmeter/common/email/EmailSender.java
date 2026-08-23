package com.tripmeter.common.email;

/**
 * The narrow surface any feature needing to email a rider goes through -
 * document expiry reminders today, potentially others later. Deliberately
 * an interface with one real implementation ({@link ResendEmailSender}),
 * same shape as {@code fuel.FuelPriceProvider}: a caller depends on this,
 * never on a specific vendor's client directly, so swapping providers is a
 * one-class change.
 */
public interface EmailSender {

    /**
     * Never throws - a transactional-mail vendor being down must not break
     * whatever business flow triggered the email. Callers decide what to do
     * with each outcome (e.g. retry a {@code FAILED} send on the next job
     * run, but don't keep retrying a permanently {@code NOT_CONFIGURED} one).
     */
    SendResult send(String toAddress, String subject, String htmlBody);

    enum SendResult {
        SENT,
        /** No provider is configured (blank API key) - an accepted deployment state, not a failure to retry. */
        NOT_CONFIGURED,
        /** The provider was called but the send didn't go through - worth retrying later. */
        FAILED
    }
}
