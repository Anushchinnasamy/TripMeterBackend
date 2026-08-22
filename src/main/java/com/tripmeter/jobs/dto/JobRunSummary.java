package com.tripmeter.jobs.dto;

public record JobRunSummary(
        int documentRemindersSent,
        int emiInstallmentsMarkedLate,
        int outboxProcessed,
        int outboxDeadLettered) {
}
