package com.tripmeter.common.logging;

import java.util.regex.Pattern;

/**
 * Best-effort redaction applied to every log message before it's written -
 * a second line of defense, not the primary one. The primary one is not
 * logging secrets in the first place; this exists because a stray
 * {@code log.debug(request)} or an exception's own message can leak a
 * bearer token, a password field, or a rider's phone number/email into logs
 * that (per the Deployment section) end up on a third party's log
 * aggregation, not just this app's own console.
 */
public final class LogMasker {

    private static final Pattern BEARER_TOKEN =
            Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+");

    private static final Pattern JSON_SECRET_FIELD = Pattern.compile(
            "(?i)(\"(?:password|secret|token|apiKey|accessToken|refreshToken|authorization)\"\\s*:\\s*\")[^\"]*(\")");

    private static final Pattern EMAIL =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private static final Pattern INDIAN_PHONE = Pattern.compile("(?<!\\d)(\\+?91)?[6-9]\\d{9}(?!\\d)");

    private LogMasker() {
    }

    public static String mask(String message) {
        if (message == null) {
            return null;
        }
        String masked = BEARER_TOKEN.matcher(message).replaceAll("$1***");
        masked = JSON_SECRET_FIELD.matcher(masked).replaceAll("$1***$2");
        masked = EMAIL.matcher(masked).replaceAll(LogMasker::maskEmail);
        masked = INDIAN_PHONE.matcher(masked).replaceAll(match -> {
            String prefix = match.group(1);
            return (prefix != null ? prefix : "") + "***";
        });
        return masked;
    }

    private static String maskEmail(java.util.regex.MatchResult match) {
        String email = match.group();
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + email.substring(at);
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
