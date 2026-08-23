package com.tripmeter.expense;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.expense.dto.CreateRecurringExpenseRequest;
import com.tripmeter.expense.dto.RecurringExpenseResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Recurring Expenses", description = "Recurring expense templates (insurance, connectivity, etc.).")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/recurring-expenses")
@RequiredArgsConstructor
public class RecurringExpenseController {

    private final RecurringExpenseService recurringExpenseService;

    @Operation(summary = "Add a recurring expense template", description = "MONTHLY or WEEKLY - feeds directly "
            + "into fixed-cost allocation for every month it's active in.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringExpenseResponse create(
            @CurrentRider UUID riderId, @Valid @RequestBody CreateRecurringExpenseRequest request) {
        return recurringExpenseService.create(riderId, request);
    }

    @Operation(summary = "List recurring expense templates")
    @GetMapping
    public List<RecurringExpenseResponse> list(
            @CurrentRider UUID riderId, @RequestParam(defaultValue = "false") boolean includeInactive) {
        return recurringExpenseService.list(riderId, includeInactive);
    }

    @Operation(summary = "Deactivate a recurring expense", description = "Stops it from being counted in future "
            + "months' fixed-cost allocation; past months are unaffected.")
    @PostMapping("/{recurringExpenseId}/deactivate")
    public RecurringExpenseResponse deactivate(@CurrentRider UUID riderId, @PathVariable UUID recurringExpenseId) {
        return recurringExpenseService.deactivate(riderId, recurringExpenseId);
    }
}
