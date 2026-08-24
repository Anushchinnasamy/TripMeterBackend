package com.tripmeter.loan;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import org.springframework.web.bind.annotation.DeleteMapping;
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

    @Operation(summary = "List this rider's loans")
    @GetMapping
    public List<LoanResponse> list(@CurrentRider UUID riderId) {
        return loanService.list(riderId);
    }

    @Operation(summary = "Create a loan", description = "Generates the full N-installment EMI schedule "
            + "immediately (reducing-balance amortisation) - emiAmount is computed if omitted. Rounding drift "
            + "across all installments is absorbed into the final one, so the schedule's closing balance is "
            + "always exactly zero.")
    @ApiResponse(responseCode = "201", content = @Content(examples = @ExampleObject(value = """
            {"id":"3fa85f64-5717-4562-b3fc-2c963f66afa6","vehicleId":"...","lenderName":"HDFC Bank",\
            "accountNumberMasked":"••••4521","principal":87450,"annualInterestRate":11.75,"tenureMonths":29,\
            "firstEmiDate":"2026-09-01","emiAmount":3312.45,"active":true,"closedAt":null}""")))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateLoanRequest request) {
        return loanService.create(riderId, request);
    }

    @Operation(summary = "Paginated EMI schedule")
    @GetMapping("/{loanId}/schedule")
    public Page<EmiPaymentResponse> getSchedule(
            @CurrentRider UUID riderId,
            @PathVariable UUID loanId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return loanService.getSchedule(riderId, loanId, page, size);
    }

    @Operation(summary = "Loan summary", description = "Total interest payable, interest paid to date, and "
            + "outstanding principal as of today.")
    @GetMapping("/{loanId}/summary")
    public LoanSummaryResponse getSummary(@CurrentRider UUID riderId, @PathVariable UUID loanId) {
        return loanService.getSummary(riderId, loanId);
    }

    @Operation(summary = "Mark one installment paid")
    @PostMapping("/{loanId}/payments/{installmentNo}/pay")
    public EmiPaymentResponse pay(
            @CurrentRider UUID riderId, @PathVariable UUID loanId, @PathVariable int installmentNo) {
        return loanService.payInstallment(riderId, loanId, installmentNo);
    }

    @Operation(summary = "Delete a loan", description = "Permanently removes the loan and its full EMI schedule, "
            + "including any already-paid installments. Does not remove EMI expense entries already recorded in "
            + "the Expenses ledger for installments paid before deletion.")
    @DeleteMapping("/{loanId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID loanId) {
        loanService.delete(riderId, loanId);
    }

    @Operation(summary = "Simulate a lump-sum prepayment", description = "Keeps EMI fixed and reduces tenure - "
            + "the option that actually minimizes total interest, versus reducing EMI at the same tenure. Doesn't "
            + "change the real schedule; a what-if projection only.")
    @PostMapping("/{loanId}/simulate-prepayment")
    public PrepaymentSimulationResponse simulatePrepayment(
            @CurrentRider UUID riderId, @PathVariable UUID loanId, @Valid @RequestBody PrepaymentSimulationRequest request) {
        return loanService.simulatePrepayment(riderId, loanId, request);
    }
}
