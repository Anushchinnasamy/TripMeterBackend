package com.tripmeter.loan;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.loan.dto.CreateLoanRequest;
import com.tripmeter.loan.dto.EmiPaymentResponse;
import com.tripmeter.loan.dto.LoanResponse;
import com.tripmeter.loan.dto.LoanSummaryResponse;
import com.tripmeter.loan.dto.PrepaymentSimulationRequest;
import com.tripmeter.loan.dto.PrepaymentSimulationResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Loans", description = "Loan and EMI schedule management, payments, and prepayment simulation.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/loans")
@RequiredArgsConstructor
public class LoanController {

    private final LoanService loanService;

    @GetMapping
    public List<LoanResponse> list(@CurrentRider UUID riderId) {
        return loanService.list(riderId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateLoanRequest request) {
        return loanService.create(riderId, request);
    }

    @GetMapping("/{loanId}/schedule")
    public Page<EmiPaymentResponse> getSchedule(
            @CurrentRider UUID riderId,
            @PathVariable UUID loanId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return loanService.getSchedule(riderId, loanId, page, size);
    }

    @GetMapping("/{loanId}/summary")
    public LoanSummaryResponse getSummary(@CurrentRider UUID riderId, @PathVariable UUID loanId) {
        return loanService.getSummary(riderId, loanId);
    }

    @PostMapping("/{loanId}/payments/{installmentNo}/pay")
    public EmiPaymentResponse pay(
            @CurrentRider UUID riderId, @PathVariable UUID loanId, @PathVariable int installmentNo) {
        return loanService.payInstallment(riderId, loanId, installmentNo);
    }

    @PostMapping("/{loanId}/simulate-prepayment")
    public PrepaymentSimulationResponse simulatePrepayment(
            @CurrentRider UUID riderId, @PathVariable UUID loanId, @Valid @RequestBody PrepaymentSimulationRequest request) {
        return loanService.simulatePrepayment(riderId, loanId, request);
    }
}
