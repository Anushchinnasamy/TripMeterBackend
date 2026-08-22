package com.tripmeter.document.dto;

import com.tripmeter.document.DocType;
import com.tripmeter.document.DocumentExpiryStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        UUID vehicleId,
        DocType docType,
        String title,
        long fileSize,
        String mimeType,
        LocalDate issueDate,
        LocalDate expiryDate,
        DocumentExpiryStatus expiryStatus,
        Long daysRemaining,
        Instant uploadedAt) {
}
