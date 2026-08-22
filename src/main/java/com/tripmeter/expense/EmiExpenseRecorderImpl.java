package com.tripmeter.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class EmiExpenseRecorderImpl implements EmiExpenseRecorder {

    private final ExpenseRepository expenseRepository;

    EmiExpenseRecorderImpl(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Override
    @Transactional
    public UUID recordEmiPayment(UUID riderId, UUID vehicleId, BigDecimal amount, Instant incurredAt, String description) {
        Expense expense = new Expense();
        expense.setRiderId(riderId);
        expense.setVehicleId(vehicleId);
        expense.setCategory(ExpenseCategory.EMI);
        expense.setAmount(amount);
        expense.setIncurredAt(incurredAt);
        expense.setDescription(description);
        // Server-originated write, not a client sync batch item - still needs a
        // client_uuid to satisfy the syncable-table uniqueness constraint.
        expense.setClientUuid(UUID.randomUUID());
        return expenseRepository.save(expense).getId();
    }
}
