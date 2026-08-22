package com.tripmeter.expense;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, UUID>, JpaSpecificationExecutor<Expense> {

    Optional<Expense> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);

    List<Expense> findByRiderId(UUID riderId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.vehicleId = :vehicleId AND e.category IN :categories")
    BigDecimal sumAmountByVehicleIdAndCategoryIn(
            @Param("vehicleId") UUID vehicleId, @Param("categories") Collection<ExpenseCategory> categories);
}
