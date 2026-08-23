package com.tripmeter.sync;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.sync.dto.SyncBatchRequest;
import com.tripmeter.sync.dto.SyncBatchResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Offline Sync", description = "Batched write endpoint for a client that queued operations while offline.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/sync")
@RequiredArgsConstructor
public class SyncController {

    private final SyncService syncService;

    @Operation(summary = "Apply a batch of queued offline writes", description = "Each operation runs through "
            + "the exact same idempotent-on-clientUuid create path its normal single-item endpoint uses (SHIFT_CREATE, "
            + "FUEL_ENTRY_CREATE, CHARGE_ENTRY_CREATE, EXPENSE_CREATE) - the same clientUuid twice is one row, not "
            + "a duplicate. One operation's failure never rolls back operations already applied earlier in the "
            + "same batch - each runs in its own transaction. Capped at 200 operations per batch.")
    @ApiResponse(responseCode = "200", content = @Content(examples = @ExampleObject(value = """
            {"results":[{"clientOperationId":"...","status":"APPLIED","resultId":"...","errorCode":null,\
            "errorMessage":null},{"clientOperationId":"...","status":"FAILED","resultId":null,\
            "errorCode":"VALIDATION_ERROR","errorMessage":"endOdometer must be >= startOdometer"}]}""")))
    @PostMapping("/batch")
    public SyncBatchResponse batch(@CurrentRider UUID riderId, @Valid @RequestBody SyncBatchRequest request) {
        return syncService.processBatch(riderId, request);
    }
}
