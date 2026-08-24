package com.tripmeter.loan;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Reducing-balance EMI math. All intermediate rate arithmetic uses a
 * high-precision {@link MathContext} so compounding error doesn't creep in
 * over a long tenure; only the final EMI and each installment's stored
 * components are rounded to 2 decimal places, exactly once each.
 */
public final class EmiScheduleGenerator {

    private static final MathContext RATE_PRECISION = new MathContext(34);
    private static final int MAX_AMORTIZATION_MONTHS_SAFETY_CAP = 2000;

    private EmiScheduleGenerator() {
    }

    public record Installment(
            int installmentNo,
            BigDecimal emiAmount,
            BigDecimal principalComponent,
            BigDecimal interestComponent,
            BigDecimal outstandingAfter) {
    }

    public static BigDecimal monthlyRate(BigDecimal annualInterestRatePercent) {
        return annualInterestRatePercent.divide(BigDecimal.valueOf(1200), RATE_PRECISION);
    }

    /** {@code EMI = P * r * (1+r)^N / ((1+r)^N - 1)}, or {@code P / N} when r is zero. */
    public static BigDecimal calculateEmi(BigDecimal principal, BigDecimal annualInterestRatePercent, int tenureMonths) {
        BigDecimal r = monthlyRate(annualInterestRatePercent);
        if (r.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(tenureMonths), 2, RoundingMode.HALF_UP);
        }
        BigDecimal onePlusR = BigDecimal.ONE.add(r);
        BigDecimal onePlusRPowN = onePlusR.pow(tenureMonths, RATE_PRECISION);
        BigDecimal numerator = principal.multiply(r, RATE_PRECISION).multiply(onePlusRPowN, RATE_PRECISION);
        BigDecimal denominator = onePlusRPowN.subtract(BigDecimal.ONE, RATE_PRECISION);
        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    /**
     * Generates exactly {@code tenureMonths} rows. The final row forces
     * {@code principalComponent = outstanding}, absorbing whatever rounding
     * drift accumulated over the previous rows so the closing balance is
     * exactly zero - never a stray paisa left over.
     */
    public static List<Installment> generateSchedule(
            BigDecimal principal, BigDecimal annualInterestRatePercent, int tenureMonths, BigDecimal emiOverride) {
        BigDecimal r = monthlyRate(annualInterestRatePercent);
        BigDecimal emi = emiOverride != null ? emiOverride : calculateEmi(principal, annualInterestRatePercent, tenureMonths);

        List<Installment> installments = new ArrayList<>(tenureMonths);
        BigDecimal outstanding = principal.setScale(2, RoundingMode.HALF_UP);

        for (int installmentNo = 1; installmentNo <= tenureMonths; installmentNo++) {
            if (outstanding.signum() <= 0) {
                installments.add(new Installment(installmentNo, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                continue;
            }

            BigDecimal interest = outstanding.multiply(r, RATE_PRECISION).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalComponent;
            BigDecimal emiThisInstallment;

            if (installmentNo < tenureMonths) {
                principalComponent = emi.subtract(interest).setScale(2, RoundingMode.HALF_UP);
            } else {
                principalComponent = outstanding;
            }
            // A custom (emiOverride) EMI can exceed what's owed - clamp so the
            // balance never overshoots zero, whichever installment that happens on.
            if (principalComponent.compareTo(outstanding) >= 0) {
                principalComponent = outstanding;
            }
            emiThisInstallment = interest.add(principalComponent).setScale(2, RoundingMode.HALF_UP);

            BigDecimal outstandingAfter = outstanding.subtract(principalComponent).setScale(2, RoundingMode.HALF_UP);
            installments.add(new Installment(installmentNo, emiThisInstallment, principalComponent, interest, outstandingAfter));
            outstanding = outstandingAfter;
        }
        return installments;
    }

    /**
     * Amortizes {@code startingOutstanding} at a fixed EMI until it hits
     * zero, absorbing drift into the final (possibly smaller) installment the
     * same way {@link #generateSchedule} does. Used by the prepayment
     * simulator, where the resulting tenure isn't known up front.
     */
    public static List<Installment> amortizeWithFixedEmi(BigDecimal startingOutstanding, BigDecimal r, BigDecimal emi) {
        List<Installment> installments = new ArrayList<>();
        BigDecimal outstanding = startingOutstanding.setScale(2, RoundingMode.HALF_UP);
        int installmentNo = 0;

        while (outstanding.signum() > 0) {
            installmentNo++;
            if (installmentNo > MAX_AMORTIZATION_MONTHS_SAFETY_CAP) {
                throw new IllegalStateException("EMI is too small relative to the interest rate to ever amortize this balance");
            }
            BigDecimal interest = outstanding.multiply(r, RATE_PRECISION).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalComponent = emi.subtract(interest).setScale(2, RoundingMode.HALF_UP);
            BigDecimal emiThisInstallment = emi;

            if (principalComponent.signum() <= 0) {
                throw new IllegalStateException("EMI does not cover the interest due - balance would never reduce");
            }
            if (principalComponent.compareTo(outstanding) >= 0) {
                principalComponent = outstanding;
                emiThisInstallment = interest.add(principalComponent).setScale(2, RoundingMode.HALF_UP);
            }

            BigDecimal outstandingAfter = outstanding.subtract(principalComponent).setScale(2, RoundingMode.HALF_UP);
            installments.add(new Installment(installmentNo, emiThisInstallment, principalComponent, interest, outstandingAfter));
            outstanding = outstandingAfter;
        }
        return installments;
    }
}
