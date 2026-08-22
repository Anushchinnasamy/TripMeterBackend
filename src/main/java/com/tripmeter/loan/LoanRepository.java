package com.tripmeter.loan;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, UUID> {

    List<Loan> findByRiderId(UUID riderId);

    @Query("SELECT COALESCE(SUM(l.emiAmount), 0) FROM Loan l WHERE l.riderId = :riderId AND l.active = true")
    BigDecimal sumActiveEmiAmount(@Param("riderId") UUID riderId);
}
