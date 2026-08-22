package com.tripmeter.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmiScheduleGeneratorTest {

    /**
     * The exact awkward case CLAUDE.md calls out: ₹87,450 at 11.75% over 29
     * months must close at exactly zero outstanding. This test must never be
     * allowed to go red.
     */
    @Test
    void the87450At1175PercentOver29MonthsCaseClosesAtExactlyZero() {
        BigDecimal principal = new BigDecimal("87450");
        BigDecimal annualRate = new BigDecimal("11.75");
        int tenureMonths = 29;

        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.generateSchedule(principal, annualRate, tenureMonths, null);

        assertThat(schedule).hasSize(29);
        EmiScheduleGenerator.Installment last = schedule.get(schedule.size() - 1);
        assertThat(last.outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(last.installmentNo()).isEqualTo(29);

        // Every installment's own arithmetic is internally consistent.
        BigDecimal outstanding = principal.setScale(2);
        for (EmiScheduleGenerator.Installment installment : schedule) {
            assertThat(installment.emiAmount())
                    .as("installment %d: emi = principal + interest", installment.installmentNo())
                    .isEqualByComparingTo(installment.principalComponent().add(installment.interestComponent()));
            assertThat(outstanding.subtract(installment.principalComponent()))
                    .as("installment %d: outstandingAfter matches", installment.installmentNo())
                    .isEqualByComparingTo(installment.outstandingAfter());
            outstanding = installment.outstandingAfter();
        }
        assertThat(outstanding).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void calculatedEmiIsPositiveAndStable() {
        BigDecimal emi = EmiScheduleGenerator.calculateEmi(new BigDecimal("87450"), new BigDecimal("11.75"), 29);
        // Sanity band - a 29-month EMI on 87,450 at ~11.75% should land comfortably between 3000 and 4000.
        assertThat(emi).isGreaterThan(new BigDecimal("3000")).isLessThan(new BigDecimal("4000"));
    }

    @Test
    void zeroInterestLoanDividesPrincipalEvenlyAndStillClosesAtZero() {
        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.generateSchedule(new BigDecimal("12000"), BigDecimal.ZERO, 12, null);

        assertThat(schedule).hasSize(12);
        assertThat(schedule.get(0).emiAmount()).isEqualByComparingTo("1000.00");
        assertThat(schedule.get(0).interestComponent()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(schedule.get(11).outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void singleInstallmentLoanPaysOffEverythingInOneShot() {
        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.generateSchedule(new BigDecimal("5000"), new BigDecimal("10"), 1, null);

        assertThat(schedule).hasSize(1);
        assertThat(schedule.get(0).outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(schedule.get(0).principalComponent()).isEqualByComparingTo("5000.00");
    }

    @Test
    void largePrincipalOverLongTenureStillClosesAtExactlyZero() {
        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.generateSchedule(new BigDecimal("1234567.89"), new BigDecimal("9.99"), 60, null);

        assertThat(schedule).hasSize(60);
        assertThat(schedule.get(59).outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void anExplicitEmiOverrideIsUsedInsteadOfTheComputedOne() {
        BigDecimal override = new BigDecimal("4000.00");
        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.generateSchedule(new BigDecimal("87450"), new BigDecimal("11.75"), 29, override);

        assertThat(schedule.get(0).emiAmount()).isEqualByComparingTo(override);
        assertThat(schedule.get(schedule.size() - 1).outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void amortizeWithFixedEmiClosesAtZeroAndAbsorbsDriftInTheFinalRow() {
        BigDecimal r = EmiScheduleGenerator.monthlyRate(new BigDecimal("11.75"));
        BigDecimal emi = EmiScheduleGenerator.calculateEmi(new BigDecimal("50000"), new BigDecimal("11.75"), 20);

        List<EmiScheduleGenerator.Installment> schedule =
                EmiScheduleGenerator.amortizeWithFixedEmi(new BigDecimal("50000"), r, emi);

        assertThat(schedule.get(schedule.size() - 1).outstandingAfter()).isEqualByComparingTo(BigDecimal.ZERO);
        // Should land at (or very near) the theoretical tenure for this EMI.
        assertThat(schedule.size()).isBetween(18, 22);
    }

    @Test
    void amortizeWithFixedEmiRejectsAnEmiThatDoesNotCoverInterest() {
        BigDecimal r = EmiScheduleGenerator.monthlyRate(new BigDecimal("11.75"));
        BigDecimal tooSmallEmi = new BigDecimal("10.00");

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> EmiScheduleGenerator.amortizeWithFixedEmi(new BigDecimal("50000"), r, tooSmallEmi))
                .isInstanceOf(IllegalStateException.class);
    }
}
