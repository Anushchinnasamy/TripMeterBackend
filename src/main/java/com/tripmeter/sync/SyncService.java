package com.tripmeter.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.metrics.TripMeterMetrics;
import com.tripmeter.expense.ExpenseService;
import com.tripmeter.expense.dto.CreateExpenseRequest;
import com.tripmeter.fuel.ChargeEntryService;
import com.tripmeter.fuel.FuelEntryService;
import com.tripmeter.fuel.dto.CreateChargeEntryRequest;
import com.tripmeter.fuel.dto.CreateFuelEntryRequest;
import com.tripmeter.shift.ShiftService;
import com.tripmeter.shift.dto.CreateShiftRequest;
import com.tripmeter.sync.dto.SyncBatchRequest;
import com.tripmeter.sync.dto.SyncBatchResponse;
import com.tripmeter.sync.dto.SyncOperationRequest;
import com.tripmeter.sync.dto.SyncOperationResult;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Processes an offline-queued batch of writes, one operation at a time, each
 * through the same idempotent-on-clientUuid {@code create} method its normal
 * single-item endpoint uses. Deliberately not {@code @Transactional} at this
 * level - each operation runs inside its own transaction (started by the
 * {@code @Transactional} create method it calls into), so one operation's
 * failure rolls back only that operation, never the ones already applied
 * earlier in the same batch.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SyncService {

    private static final int MAX_BATCH_SIZE = 200;

    private final ShiftService shiftService;
    private final FuelEntryService fuelEntryService;
    private final ChargeEntryService chargeEntryService;
    private final ExpenseService expenseService;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final TripMeterMetrics metrics;

    public SyncBatchResponse processBatch(UUID riderId, SyncBatchRequest request) {
        if (request.operations().size() > MAX_BATCH_SIZE) {
            throw new BusinessException(ErrorCode.BATCH_TOO_LARGE, "Batch must not exceed " + MAX_BATCH_SIZE + " operations");
        }
        metrics.recordSyncBatchSize(request.operations().size());

        return new SyncBatchResponse(request.operations().stream()
                .map(operation -> processOperation(riderId, operation))
                .toList());
    }

    private SyncOperationResult processOperation(UUID riderId, SyncOperationRequest operation) {
        try {
            UUID resultId = switch (operation.type()) {
                case SHIFT_CREATE -> shiftService
                        .create(riderId, convertAndValidate(operation.payload(), CreateShiftRequest.class))
                        .id();
                case FUEL_ENTRY_CREATE -> fuelEntryService
                        .create(riderId, convertAndValidate(operation.payload(), CreateFuelEntryRequest.class))
                        .id();
                case CHARGE_ENTRY_CREATE -> chargeEntryService
                        .create(riderId, convertAndValidate(operation.payload(), CreateChargeEntryRequest.class))
                        .id();
                case EXPENSE_CREATE -> expenseService
                        .create(riderId, convertAndValidate(operation.payload(), CreateExpenseRequest.class))
                        .id();
            };
            return SyncOperationResult.applied(operation.clientOperationId(), resultId);
        } catch (BusinessException e) {
            return SyncOperationResult.failed(operation.clientOperationId(), e.getErrorCode().name(), e.getMessage());
        } catch (RuntimeException e) {
            log.error("Unexpected error processing sync operation {}", operation.clientOperationId(), e);
            return SyncOperationResult.failed(
                    operation.clientOperationId(), ErrorCode.INTERNAL_ERROR.name(), "Unexpected error processing this operation");
        }
    }

    private <T> T convertAndValidate(Map<String, Object> payload, Class<T> type) {
        T request;
        try {
            request = objectMapper.convertValue(payload, type);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Malformed payload for this operation: " + e.getMessage());
        }

        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .collect(Collectors.joining("; "));
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, message);
        }
        return request;
    }
}
