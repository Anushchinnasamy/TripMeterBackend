package com.tripmeter.sync.dto;

import java.util.List;

public record SyncBatchResponse(List<SyncOperationResult> results) {
}
