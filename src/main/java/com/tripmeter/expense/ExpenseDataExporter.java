package com.tripmeter.expense;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.expense.dto.ExpenseResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class ExpenseDataExporter implements RiderDataExporter {

    private final ExpenseRepository expenseRepository;

    @Override
    public String sectionName() {
        return "expenses";
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExpenseResponse> exportForRider(UUID riderId) {
        return expenseRepository.findByRiderId(riderId).stream().map(ExpenseService::toResponse).toList();
    }
}
