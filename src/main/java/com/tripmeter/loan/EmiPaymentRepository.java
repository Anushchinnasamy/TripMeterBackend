package com.tripmeter.loan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmiPaymentRepository extends JpaRepository<EmiPayment, UUID> {

    List<EmiPayment> findByLoanIdOrderByInstallmentNoAsc(UUID loanId);

    Page<EmiPayment> findByLoanIdOrderByInstallmentNoAsc(UUID loanId, Pageable pageable);

    Optional<EmiPayment> findByLoanIdAndInstallmentNo(UUID loanId, int installmentNo);

    void deleteByLoanId(UUID loanId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE EmiPayment e SET e.status = com.tripmeter.loan.EmiStatus.LATE "
            + "WHERE e.status = com.tripmeter.loan.EmiStatus.DUE AND e.dueDate < :today")
    int markOverdueAsLate(@Param("today") LocalDate today);
}
