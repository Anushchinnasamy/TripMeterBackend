package com.tripmeter.expense;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.expense.dto.RecurringExpenseResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class RecurringExpenseDataExporter implements RiderDataExporter {

    private final RecurringExpenseRepository recurringExpenseRepository;

    @Override
    public String sectionName() {
        return "recurringExpenses";
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecurringExpenseResponse> exportForRider(UUID riderId) {
        return recurringExpenseRepository.findByRiderId(riderId).stream()
                .map(RecurringExpenseService::toResponse)
                .toList();
    }
}
