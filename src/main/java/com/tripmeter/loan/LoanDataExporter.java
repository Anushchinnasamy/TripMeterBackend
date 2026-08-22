package com.tripmeter.loan;

import com.tripmeter.export.RiderDataExporter;
import com.tripmeter.loan.dto.LoanExportDto;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class LoanDataExporter implements RiderDataExporter {

    private final LoanRepository loanRepository;
    private final EmiPaymentRepository emiPaymentRepository;

    @Override
    public String sectionName() {
        return "loans";
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoanExportDto> exportForRider(UUID riderId) {
        return loanRepository.findByRiderId(riderId).stream().map(this::toExportDto).toList();
    }

    private LoanExportDto toExportDto(Loan loan) {
        var schedule = emiPaymentRepository.findByLoanIdOrderByInstallmentNoAsc(loan.getId()).stream()
                .map(LoanService::toResponse)
                .toList();
        return new LoanExportDto(
                loan.getId(), loan.getVehicleId(), loan.getLenderName(), loan.getAccountNumber(), loan.getPrincipal(),
                loan.getAnnualInterestRate(), loan.getTenureMonths(), loan.getFirstEmiDate(), loan.getEmiAmount(),
                loan.isActive(), loan.getClosedAt(), schedule);
    }
}
