package com.tripmeter.expense;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.IndiaTime;
import com.tripmeter.expense.dto.CreateExpenseRequest;
import com.tripmeter.expense.dto.ExpenseResponse;
import com.tripmeter.expense.dto.FixedCostAllocationResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Expenses", description = "One-off expense entries.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;
    private final FixedCostAllocator fixedCostAllocator;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateExpenseRequest request) {
        return expenseService.create(riderId, request);
    }

    @GetMapping
    public List<ExpenseResponse> list(
            @CurrentRider UUID riderId,
            @RequestParam(required = false) UUID vehicleId,
            @RequestParam(required = false) ExpenseCategory category,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        Instant fromInstant = from == null ? null : IndiaTime.startOfDay(from);
        Instant toInstant = to == null ? null : IndiaTime.endOfDay(to);
        return expenseService.list(riderId, vehicleId, category, fromInstant, toInstant);
    }

    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID expenseId) {
        expenseService.delete(riderId, expenseId);
    }

    @GetMapping("/fixed-cost-allocation")
    public FixedCostAllocationResponse fixedCostAllocation(
            @CurrentRider UUID riderId, @RequestParam String yearMonth) {
        YearMonth parsed;
        try {
            parsed = YearMonth.parse(yearMonth);
        } catch (java.time.format.DateTimeParseException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "yearMonth must be in yyyy-MM format");
        }
        return fixedCostAllocator.allocateForMonth(riderId, parsed);
    }
}
