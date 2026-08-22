package com.tripmeter.common.crypto;

/**
 * Produces the plaintext {@code *_masked} companion stored alongside every
 * encrypted column, written once at save time so lists and dashboards never
 * need to decrypt. The full value is available only through the single
 * step-up-gated reveal endpoint for that field.
 */
public final class Masker {

    private static final String BULLET = "•";

    private Masker() {
    }

    /** "9876543210" -> "••••••3210" */
    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() <= 4) {
            return BULLET.repeat(Math.max(digits.length(), 1));
        }
        String lastFour = digits.substring(digits.length() - 4);
        return BULLET.repeat(digits.length() - 4) + lastFour;
    }

    /** "DL142019SOMELICENCE5678" -> "DL14 ****5678" */
    public static String maskLicence(String licenceNumber) {
        return maskKeepFirstAndLast(licenceNumber, 4, 4);
    }

    /** "TN11AB1234" -> "TN11 **1234" */
    public static String maskRegistration(String registrationNo) {
        return maskKeepFirstAndLast(registrationNo, 4, 4);
    }

    /** "1234567890123456" -> "••••3456" (bank / loan account numbers) */
    public static String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return null;
        }
        String value = accountNumber.trim();
        if (value.length() <= 4) {
            return BULLET.repeat(Math.max(value.length(), 1));
        }
        return BULLET.repeat(4) + value.substring(value.length() - 4);
    }

    private static String maskKeepFirstAndLast(String value, int keepStart, int keepEnd) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= keepStart + keepEnd) {
            return "*".repeat(trimmed.length());
        }
        String prefix = trimmed.substring(0, keepStart);
        String suffix = trimmed.substring(trimmed.length() - keepEnd);
        return prefix + " " + "*".repeat(4) + suffix;
    }
}
