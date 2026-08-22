package com.tripmeter.expense;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    Optional<Expense> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);
}
