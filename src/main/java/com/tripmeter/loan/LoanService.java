package com.tripmeter.loan;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.common.crypto.Masker;
import com.tripmeter.expense.EmiExpenseRecorder;
import com.tripmeter.loan.dto.CreateLoanRequest;
import com.tripmeter.loan.dto.EmiPaymentResponse;
import com.tripmeter.loan.dto.LoanResponse;
import com.tripmeter.loan.dto.LoanSummaryResponse;
import com.tripmeter.loan.dto.PrepaymentSimulationRequest;
import com.tripmeter.loan.dto.PrepaymentSimulationResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanService implements LoanQueryService {

    private final LoanRepository loanRepository;
    private final EmiPaymentRepository emiPaymentRepository;
    private final EmiExpenseRecorder emiExpenseRecorder;

    @Transactional(readOnly = true)
    public List<LoanResponse> list(UUID riderId) {
        return loanRepository.findByRiderId(riderId).stream().map(LoanService::toResponse).toList();
    }

    @Transactional
    public LoanResponse create(UUID riderId, CreateLoanRequest request) {
        BigDecimal emiAmount = request.emiAmount() != null
                ? request.emiAmount()
                : EmiScheduleGenerator.calculateEmi(request.principal(), request.annualInterestRate(), request.tenureMonths());

        Loan loan = new Loan();
        loan.setRiderId(riderId);
        loan.setVehicleId(request.vehicleId());
        loan.setLenderName(request.lenderName().trim());
        loan.setAccountNumber(request.accountNumber().trim());
        loan.setAccountNumberMasked(Masker.maskAccountNumber(request.accountNumber()));
        loan.setPrincipal(request.principal());
        loan.setAnnualInterestRate(request.annualInterestRate());
        loan.setTenureMonths(request.tenureMonths());
        loan.setFirstEmiDate(request.firstEmiDate());
        loan.setEmiAmount(emiAmount);
        loan = loanRepository.save(loan);

        List<EmiScheduleGenerator.Installment> schedule = EmiScheduleGenerator.generateSchedule(
                request.principal(), request.annualInterestRate(), request.tenureMonths(), emiAmount);

        List<EmiPayment> rows = new ArrayList<>(schedule.size());
        for (EmiScheduleGenerator.Installment installment : schedule) {
            EmiPayment payment = new EmiPayment();
            payment.setLoanId(loan.getId());
            payment.setInstallmentNo(installment.installmentNo());
            payment.setDueDate(request.firstEmiDate().plusMonths(installment.installmentNo() - 1L));
            payment.setEmiAmount(installment.emiAmount());
            payment.setPrincipalComponent(installment.principalComponent());
            payment.setInterestComponent(installment.interestComponent());
            payment.setOutstandingAfter(installment.outstandingAfter());
            payment.setStatus(EmiStatus.DUE);
            rows.add(payment);
        }
        emiPaymentRepository.saveAll(rows);

        return toResponse(loan);
    }

    @Transactional(readOnly = true)
    public Page<EmiPaymentResponse> getSchedule(UUID riderId, UUID loanId, int page, int size) {
        findOwned(riderId, loanId);
        return emiPaymentRepository
                .findByLoanIdOrderByInstallmentNoAsc(loanId, PageRequest.of(page, size))
                .map(LoanService::toResponse);
    }

    @Transactional(readOnly = true)
    public LoanSummaryResponse getSummary(UUID riderId, UUID loanId) {
        Loan loan = findOwned(riderId, loanId);
        List<EmiPayment> installments = emiPaymentRepository.findByLoanIdOrderByInstallmentNoAsc(loanId);

        BigDecimal totalInterestPayable = installments.stream()
                .map(EmiPayment::getInterestComponent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<EmiPayment> paid = installments.stream().filter(p -> p.getStatus() == EmiStatus.PAID).toList();
        BigDecimal interestPaidToDate = paid.stream()
                .map(EmiPayment::getInterestComponent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal outstandingPrincipal = paid.stream()
                .max((a, b) -> Integer.compare(a.getInstallmentNo(), b.getInstallmentNo()))
                .map(EmiPayment::getOutstandingAfter)
                .orElse(loan.getPrincipal());

        int installmentsRemaining = (int) installments.stream().filter(p -> p.getStatus() != EmiStatus.PAID).count();

        java.time.LocalDate nextDueDate = installments.stream()
                .filter(p -> p.getStatus() != EmiStatus.PAID)
                .map(EmiPayment::getDueDate)
                .min(java.time.LocalDate::compareTo)
                .orElse(null);

        BigDecimal repaidPrincipal = loan.getPrincipal().subtract(outstandingPrincipal);
        BigDecimal percentRepaid = MoneyUtil.percent(
                MoneyUtil.safeDivide(repaidPrincipal.multiply(BigDecimal.valueOf(100)), loan.getPrincipal(), 4));

        return new LoanSummaryResponse(
                loan.getEmiAmount(), MoneyUtil.money(totalInterestPayable), MoneyUtil.money(interestPaidToDate),
                MoneyUtil.money(outstandingPrincipal), installmentsRemaining, nextDueDate, percentRepaid);
    }

    @Transactional
    public EmiPaymentResponse payInstallment(UUID riderId, UUID loanId, int installmentNo) {
        Loan loan = findOwned(riderId, loanId);
        EmiPayment payment = emiPaymentRepository.findByLoanIdAndInstallmentNo(loanId, installmentNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Installment not found"));
        if (payment.getStatus() == EmiStatus.PAID) {
            throw new BusinessException(ErrorCode.CONFLICT, "Installment already paid");
        }

        Instant now = Instant.now();
        payment.setStatus(EmiStatus.PAID);
        payment.setPaidAt(now);
        payment.setPaidAmount(payment.getEmiAmount());
        emiPaymentRepository.save(payment);

        emiExpenseRecorder.recordEmiPayment(
                riderId, loan.getVehicleId(), payment.getPaidAmount(), now,
                "EMI installment #" + installmentNo + " - " + loan.getLenderName());

        boolean allPaid = emiPaymentRepository.findByLoanIdOrderByInstallmentNoAsc(loanId).stream()
                .allMatch(p -> p.getStatus() == EmiStatus.PAID);
        if (allPaid && loan.isActive()) {
            loan.setActive(false);
            loan.setClosedAt(now);
            loanRepository.save(loan);
        }

        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public PrepaymentSimulationResponse simulatePrepayment(UUID riderId, UUID loanId, PrepaymentSimulationRequest request) {
        Loan loan = findOwned(riderId, loanId);
        if (request.month() >= loan.getTenureMonths()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Prepayment month must be before the final installment");
        }

        List<EmiScheduleGenerator.Installment> originalSchedule = EmiScheduleGenerator.generateSchedule(
                loan.getPrincipal(), loan.getAnnualInterestRate(), loan.getTenureMonths(), loan.getEmiAmount());
        BigDecimal originalTotalInterest = originalSchedule.stream()
                .map(EmiScheduleGenerator.Installment::interestComponent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        EmiScheduleGenerator.Installment atPrepayment = originalSchedule.get(request.month() - 1);
        BigDecimal outstandingAfterPrepaymentMonth = atPrepayment.outstandingAfter();
        BigDecimal reducedOutstanding = outstandingAfterPrepaymentMonth.subtract(request.amount()).max(BigDecimal.ZERO);

        BigDecimal interestBeforePrepayment = originalSchedule.stream()
                .limit(request.month())
                .map(EmiScheduleGenerator.Installment::interestComponent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal r = EmiScheduleGenerator.monthlyRate(loan.getAnnualInterestRate());
        List<EmiScheduleGenerator.Installment> remaining = reducedOutstanding.signum() == 0
                ? List.of()
                : EmiScheduleGenerator.amortizeWithFixedEmi(reducedOutstanding, r, loan.getEmiAmount());
        BigDecimal interestAfterPrepayment = remaining.stream()
                .map(EmiScheduleGenerator.Installment::interestComponent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int revisedTenureMonths = request.month() + remaining.size();
        BigDecimal revisedTotalInterest = interestBeforePrepayment.add(interestAfterPrepayment);

        return new PrepaymentSimulationResponse(
                loan.getTenureMonths(),
                MoneyUtil.money(originalTotalInterest),
                revisedTenureMonths,
                MoneyUtil.money(revisedTotalInterest),
                MoneyUtil.money(originalTotalInterest.subtract(revisedTotalInterest)),
                loan.getTenureMonths() - revisedTenureMonths);
    }

    @Transactional
    public void delete(UUID riderId, UUID loanId) {
        Loan loan = findOwned(riderId, loanId);
        emiPaymentRepository.deleteByLoanId(loan.getId());
        loanRepository.delete(loan);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalActiveEmiAmount(UUID riderId) {
        return loanRepository.sumActiveEmiAmount(riderId);
    }

    private Loan findOwned(UUID riderId, UUID loanId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Loan not found"));
        if (!loan.getRiderId().equals(riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Loan not found");
        }
        return loan;
    }

    private static LoanResponse toResponse(Loan loan) {
        return new LoanResponse(
                loan.getId(), loan.getVehicleId(), loan.getLenderName(), loan.getAccountNumberMasked(),
                loan.getPrincipal(), loan.getAnnualInterestRate(), loan.getTenureMonths(), loan.getFirstEmiDate(),
                loan.getEmiAmount(), loan.isActive(), loan.getClosedAt());
    }

    static EmiPaymentResponse toResponse(EmiPayment payment) {
        return new EmiPaymentResponse(
                payment.getId(), payment.getInstallmentNo(), payment.getDueDate(), payment.getEmiAmount(),
                payment.getPrincipalComponent(), payment.getInterestComponent(), payment.getOutstandingAfter(),
                payment.getStatus(), payment.getPaidAt(), payment.getPaidAmount());
    }
}
