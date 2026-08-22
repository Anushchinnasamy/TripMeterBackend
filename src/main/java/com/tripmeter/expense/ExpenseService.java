package com.tripmeter.expense;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.expense.dto.CreateExpenseRequest;
import com.tripmeter.expense.dto.ExpenseResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final VehicleQueryService vehicleQueryService;

    @Transactional
    public ExpenseResponse create(UUID riderId, CreateExpenseRequest request) {
        return expenseRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(ExpenseService::toResponse)
                .orElseGet(() -> doCreate(riderId, request));
    }

    private ExpenseResponse doCreate(UUID riderId, CreateExpenseRequest request) {
        if (request.vehicleId() != null && !vehicleQueryService.existsForRider(request.vehicleId(), riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }

        Expense expense = new Expense();
        expense.setRiderId(riderId);
        expense.setVehicleId(request.vehicleId());
        expense.setCategory(request.category());
        expense.setAmount(request.amount());
        expense.setIncurredAt(request.incurredAt());
        expense.setDescription(request.description());
        expense.setOdometer(request.odometer());
        expense.setClientUuid(request.clientUuid());

        expense = expenseRepository.save(expense);
        return toResponse(expense);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> list(
            UUID riderId, UUID vehicleId, ExpenseCategory category, Instant from, Instant to) {
        var spec = ExpenseSpecifications.filter(riderId, vehicleId, category, from, to);
        return expenseRepository.findAll(spec).stream().map(ExpenseService::toResponse).toList();
    }

    @Transactional
    public void delete(UUID riderId, UUID expenseId) {
        Expense expense = findOwned(riderId, expenseId);
        expenseRepository.delete(expense);
    }

    private Expense findOwned(UUID riderId, UUID expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Expense not found"));
        if (!expense.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Expense not found");
        }
        return expense;
    }

    private static ExpenseResponse toResponse(Expense expense) {
        return new ExpenseResponse(
                expense.getId(), expense.getVehicleId(), expense.getCategory(), expense.getAmount(),
                expense.getIncurredAt(), expense.getDescription(), expense.getOdometer(), expense.getClientUuid());
    }
}
