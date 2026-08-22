package com.tripmeter.expense;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.expense.dto.CreateRecurringExpenseRequest;
import com.tripmeter.expense.dto.RecurringExpenseResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecurringExpenseService {

    private final RecurringExpenseRepository recurringExpenseRepository;
    private final VehicleQueryService vehicleQueryService;

    @Transactional
    public RecurringExpenseResponse create(UUID riderId, CreateRecurringExpenseRequest request) {
        if (request.vehicleId() != null && !vehicleQueryService.existsForRider(request.vehicleId(), riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "endDate must not be before startDate");
        }

        RecurringExpense recurring = new RecurringExpense();
        recurring.setRiderId(riderId);
        recurring.setVehicleId(request.vehicleId());
        recurring.setCategory(request.category());
        recurring.setAmount(request.amount());
        recurring.setPeriod(request.period());
        recurring.setStartDate(request.startDate());
        recurring.setEndDate(request.endDate());
        recurring.setActive(true);

        recurring = recurringExpenseRepository.save(recurring);
        return toResponse(recurring);
    }

    @Transactional(readOnly = true)
    public List<RecurringExpenseResponse> list(UUID riderId, boolean includeInactive) {
        List<RecurringExpense> rows = includeInactive
                ? recurringExpenseRepository.findByRiderId(riderId)
                : recurringExpenseRepository.findByRiderIdAndActiveTrue(riderId);
        return rows.stream().map(RecurringExpenseService::toResponse).toList();
    }

    @Transactional
    public RecurringExpenseResponse deactivate(UUID riderId, UUID recurringExpenseId) {
        RecurringExpense recurring = findOwned(riderId, recurringExpenseId);
        recurring.setActive(false);
        recurringExpenseRepository.save(recurring);
        return toResponse(recurring);
    }

    private RecurringExpense findOwned(UUID riderId, UUID recurringExpenseId) {
        RecurringExpense recurring = recurringExpenseRepository.findById(recurringExpenseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Recurring expense not found"));
        if (!recurring.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Recurring expense not found");
        }
        return recurring;
    }

    private static RecurringExpenseResponse toResponse(RecurringExpense recurring) {
        return new RecurringExpenseResponse(
                recurring.getId(), recurring.getVehicleId(), recurring.getCategory(), recurring.getAmount(),
                recurring.getPeriod(), recurring.getStartDate(), recurring.getEndDate(), recurring.isActive());
    }
}
