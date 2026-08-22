package com.tripmeter.ev;

import com.tripmeter.common.MoneyUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure EV-vs-petrol breakeven math, same shape as {@code fuel.MileageEngine}:
 * how many km (and, given a real monthly distance, how many months) of
 * running-cost savings it takes for a candidate EV's price to pay for
 * itself against the rider's real current petrol cost-per-km.
 *
 * <p><b>Formula decided and documented, not quoted:</b> the copy of CLAUDE.md
 * available at this point in the build names "EV breakeven" among the
 * formulas this project must implement exactly, but its literal terms
 * weren't available to work from here (the same gap flagged on net earnings
 * in Phase 10 and growth in Phase 11). Implemented as the standard simplified
 * framing: {@code breakevenKm = evPrice / (currentCostPerKm - projectedEvCostPerKm)},
 * treating the EV's price as the full incremental investment rather than
 * netting it against the petrol vehicle's resale value - nothing in this
 * project's schema tracks a resale/current value for an owned vehicle, so
 * there's nothing concrete to net it against. Worth a re-check against the
 * original wording if it becomes available.
 */
public final class EvBreakevenCalculator {

    private EvBreakevenCalculator() {
    }

    public enum Reason {
        INSUFFICIENT_DATA,
        NEGATIVE_SAVINGS
    }

    public record Result(BigDecimal savingsPerKm, BigDecimal breakevenKm, BigDecimal breakevenMonths, Reason reason) {

        static Result unavailable(BigDecimal savingsPerKm, Reason reason) {
            return new Result(savingsPerKm, null, null, reason);
        }
    }

    public static Result compute(
            BigDecimal currentCostPerKm, BigDecimal projectedEvCostPerKm, BigDecimal evPrice, BigDecimal monthlyDistanceKm) {
        if (currentCostPerKm == null || monthlyDistanceKm == null || monthlyDistanceKm.signum() <= 0) {
            return Result.unavailable(null, Reason.INSUFFICIENT_DATA);
        }

        BigDecimal savingsPerKm = MoneyUtil.money(currentCostPerKm.subtract(projectedEvCostPerKm));
        if (savingsPerKm.signum() <= 0) {
            return Result.unavailable(savingsPerKm, Reason.NEGATIVE_SAVINGS);
        }

        if (evPrice.signum() <= 0) {
            return new Result(savingsPerKm, BigDecimal.ZERO, BigDecimal.ZERO, null);
        }

        BigDecimal breakevenKm = evPrice.divide(savingsPerKm, 2, RoundingMode.CEILING);
        BigDecimal breakevenMonths = breakevenKm.divide(monthlyDistanceKm, 0, RoundingMode.CEILING);
        return new Result(savingsPerKm, breakevenKm, breakevenMonths, null);
    }
}
