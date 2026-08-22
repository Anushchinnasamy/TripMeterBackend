package com.tripmeter.export.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record DataExportResponse(UUID riderId, Instant generatedAt, Map<String, Object> sections) {
}
