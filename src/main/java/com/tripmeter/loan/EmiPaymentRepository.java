package com.tripmeter.loan;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmiPaymentRepository extends JpaRepository<EmiPayment, UUID> {

    List<EmiPayment> findByLoanIdOrderByInstallmentNoAsc(UUID loanId);
}
