package com.tripmeter.jobs;

import java.time.LocalDate;
import java.util.UUID;

/** Mirrors the JSON keys {@code shift.ShiftService.emitSummaryRecompute} writes into the outbox payload. */
record OutboxSummaryRecomputePayload(UUID riderId, UUID vehicleId, LocalDate summaryDate) {
}
