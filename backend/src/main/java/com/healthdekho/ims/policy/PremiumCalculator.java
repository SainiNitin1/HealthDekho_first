package com.healthdekho.ims.policy;

import com.healthdekho.ims.product.PremiumFrequency;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Deterministic policy arithmetic. No AI, no I/O, no clock: the same inputs always give the same result.
 *
 * <ul>
 *   <li>installments = term in months / months per premium frequency</li>
 *   <li>total premium payable = premium amount x installments (BigDecimal, scale 2)</li>
 *   <li>maturity date = start date + term - 1 day</li>
 *   <li>installment n is due (n - 1) frequency periods after the start date; grace ends one month after the due date</li>
 * </ul>
 */
@Component
public class PremiumCalculator {

    private static final int MONEY_SCALE = 2;
    private static final int GRACE_PERIOD_MONTHS = 1;

    public record ScheduledInstallment(int number, LocalDate dueDate, LocalDate gracePeriodEndDate, BigDecimal amount) {
    }

    /** True when the term is a positive whole number of premium periods. */
    public boolean hasWholeInstallments(int termMonths, PremiumFrequency frequency) {
        return termMonths > 0 && termMonths % frequency.months() == 0;
    }

    public int installmentCount(int termMonths, PremiumFrequency frequency) {
        if (!hasWholeInstallments(termMonths, frequency)) {
            throw new IllegalArgumentException(
                    "A term of %d months is not a whole number of %s premium periods.".formatted(termMonths, frequency));
        }
        return termMonths / frequency.months();
    }

    public BigDecimal totalPremiumPayable(BigDecimal premiumAmount, int termMonths, PremiumFrequency frequency) {
        requirePositive(premiumAmount);
        return premiumAmount
                .multiply(BigDecimal.valueOf(installmentCount(termMonths, frequency)))
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public LocalDate maturityDate(LocalDate startDate, int termMonths) {
        if (termMonths <= 0) {
            throw new IllegalArgumentException("Term must be positive.");
        }
        return startDate.plusMonths(termMonths).minusDays(1);
    }

    public List<ScheduledInstallment> schedule(LocalDate startDate, BigDecimal premiumAmount, int termMonths,
                                               PremiumFrequency frequency) {
        requirePositive(premiumAmount);
        BigDecimal amount = premiumAmount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        int count = installmentCount(termMonths, frequency);
        return IntStream.rangeClosed(1, count)
                .mapToObj(number -> {
                    // Always offset from the start date, so a 31st start does not drift after a short month.
                    LocalDate dueDate = startDate.plusMonths((long) (number - 1) * frequency.months());
                    return new ScheduledInstallment(number, dueDate, dueDate.plusMonths(GRACE_PERIOD_MONTHS), amount);
                })
                .toList();
    }

    private static void requirePositive(BigDecimal premiumAmount) {
        if (premiumAmount == null || premiumAmount.signum() <= 0) {
            throw new IllegalArgumentException("Premium amount must be positive.");
        }
    }
}
