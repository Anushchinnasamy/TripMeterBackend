package com.tripmeter.common.sms;

/**
 * The narrow surface any feature needing to text a rider goes through -
 * recovery-phone OTP today. Deliberately an interface with one real
 * implementation ({@link HttpSmsSender}), same shape as
 * {@code common.email.EmailSender} and {@code fuel.FuelPriceProvider}: a
 * caller depends on this, never on a specific vendor's client directly, so
 * swapping providers is a one-class change.
 */
public interface SmsSender {

    /**
     * Never throws - an SMS vendor being down must not surface as an
     * unhandled 500 in whatever flow triggered the text. Callers decide what
     * to do with each outcome (e.g. only store an OTP once it was SENT).
     */
    SendResult send(String toPhoneNumber, String message);

    enum SendResult {
        SENT,
        /** No provider is configured (blank provider URL) - an accepted deployment state, not a failure to retry. */
        NOT_CONFIGURED,
        /** The provider was called but the send didn't go through - worth retrying later. */
        FAILED
    }
}
