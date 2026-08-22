package com.tripmeter.sync.dto;

import java.util.UUID;

public record SyncOperationResult(
        UUID clientOperationId,
        Status status,
        UUID resultId,
        String errorCode,
        String errorMessage) {

    public enum Status {
        APPLIED,
        FAILED
    }

    public static SyncOperationResult applied(UUID clientOperationId, UUID resultId) {
        return new SyncOperationResult(clientOperationId, Status.APPLIED, resultId, null, null);
    }

    public static SyncOperationResult failed(UUID clientOperationId, String errorCode, String errorMessage) {
        return new SyncOperationResult(clientOperationId, Status.FAILED, null, errorCode, errorMessage);
    }
}
