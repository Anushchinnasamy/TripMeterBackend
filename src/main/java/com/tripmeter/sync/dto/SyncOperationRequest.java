package com.tripmeter.sync.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/**
 * {@code clientOperationId} is the batch-envelope correlation key the client
 * uses to match this operation to its result - distinct from the
 * {@code clientUuid} inside {@code payload}, which is the entity's own
 * idempotency key (unchanged from every other create endpoint).
 */
public record SyncOperationRequest(
        @NotNull UUID clientOperationId,
        @NotNull SyncOperationType type,
        @NotNull Map<String, Object> payload) {
}
