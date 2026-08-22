package com.tripmeter.sync;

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

    @PostMapping("/batch")
    public SyncBatchResponse batch(@CurrentRider UUID riderId, @Valid @RequestBody SyncBatchRequest request) {
        return syncService.processBatch(riderId, request);
    }
}
