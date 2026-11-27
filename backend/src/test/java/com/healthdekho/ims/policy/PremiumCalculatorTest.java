package com.healthdekho.ims.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.healthdekho.ims.policy.PremiumCalculator.ScheduledInstallment;
import com.healthdekho.ims.product.PremiumFrequency;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PremiumCalculatorTest {

    private final PremiumCalculator calculator = new PremiumCalculator();

    @ParameterizedTest
    @CsvSource({
            "240, MONTHLY, 240",
            "120, QUARTERLY, 40",
            "180, HALF_YEARLY, 30",
            "12, YEARLY, 1",
            "360, YEARLY, 30"})
    void installmentCountIsTermDividedByFrequency(int termMonths, PremiumFrequency frequency, int expected) {
        assertThat(calculator.installmentCount(termMonths, frequency)).isEqualTo(expected);
    }

    @Test
    @DisplayName("REG-01 Total premium payable = premium x number of installments")
    void totalPremiumMatchesTheBriefSamples() {
        // Policy 3001 in the brief: 1250.00 monthly for 240 months = 300000.00
        assertThat(calculator.totalPremiumPayable(new BigDecimal("1250.00"), 240, PremiumFrequency.MONTHLY))
                .isEqualByComparingTo("300000.00");
        // Policy 3002 in the brief: 18000.00 yearly for 12 months = 18000.00
        assertThat(calculator.totalPremiumPayable(new BigDecimal("18000.00"), 12, PremiumFrequency.YEARLY))
                .isEqualByComparingTo("18000.00");
    }

    @Test
    @DisplayName("REG-02 Total premium is BigDecimal with two decimal places")
    void totalPremiumAlwaysHasTwoDecimalPlaces() {
        BigDecimal total = calculator.totalPremiumPayable(new BigDecimal("7500"), 120, PremiumFrequency.QUARTERLY);
        assertThat(total.scale()).isEqualTo(2);
        assertThat(total).isEqualByComparingTo("300000.00");
    }

    @Test
    @DisplayName("REG-03 Maturity date = start date + term - 1 day")
    void maturityIsStartPlusTermMinusOneDay() {
        assertThat(calculator.maturityDate(LocalDate.of(2026, 11, 20), 240)).isEqualTo(LocalDate.of(2046, 11, 19));
        assertThat(calculator.maturityDate(LocalDate.of(2026, 11, 20), 12)).isEqualTo(LocalDate.of(2027, 11, 19));
    }

    @Test
    @DisplayName("REG-04 Installment schedule matches the brief sample")
    void scheduleMatchesTheBriefSample() {
        List<ScheduledInstallment> schedule = calculator.schedule(LocalDate.of(2026, 11, 20),
                new BigDecimal("1250.00"), 240, PremiumFrequency.MONTHLY);

        assertThat(schedule).hasSize(240);
        assertThat(schedule.get(0)).isEqualTo(new ScheduledInstallment(1, LocalDate.of(2026, 11, 20),
                LocalDate.of(2026, 12, 20), new BigDecimal("1250.00")));
        assertThat(schedule.get(1).dueDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(schedule.get(1).gracePeriodEndDate()).isEqualTo(LocalDate.of(2027, 1, 20));
        assertThat(schedule.get(2).dueDate()).isEqualTo(LocalDate.of(2027, 1, 20));
        assertThat(schedule.get(239).dueDate()).isEqualTo(LocalDate.of(2046, 10, 20));
    }

    @Test
    @DisplayName("REG-05 Installment schedule sums to the total premium")
    void scheduleSumsToTheTotalPremium() {
        BigDecimal premium = new BigDecimal("12000.00");
        BigDecimal sum = calculator.schedule(LocalDate.of(2027, 1, 1), premium, 180, PremiumFrequency.HALF_YEARLY)
                .stream().map(ScheduledInstallment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(
                calculator.totalPremiumPayable(premium, 180, PremiumFrequency.HALF_YEARLY));
    }

    @Test
    @DisplayName("REG-06 Month-end start date does not drift")
    void monthEndStartDoesNotDriftAfterAShortMonth() {
        List<ScheduledInstallment> schedule = calculator.schedule(LocalDate.of(2027, 1, 31),
                new BigDecimal("100.00"), 12, PremiumFrequency.MONTHLY);
        assertThat(schedule.get(1).dueDate()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(schedule.get(2).dueDate()).isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    @DisplayName("REG-07 Term must be a whole number of premium periods")
    void rejectsTermsThatAreNotWholePremiumPeriods() {
        assertThat(calculator.hasWholeInstallments(10, PremiumFrequency.QUARTERLY)).isFalse();
        assertThat(calculator.hasWholeInstallments(0, PremiumFrequency.MONTHLY)).isFalse();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> calculator.installmentCount(10, PremiumFrequency.QUARTERLY));
    }

    @Test
    @DisplayName("REG-08 Premium amount must be positive")
    void rejectsNonPositivePremium() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> calculator.totalPremiumPayable(BigDecimal.ZERO, 12, PremiumFrequency.MONTHLY));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> calculator.schedule(LocalDate.now(), null, 12, PremiumFrequency.MONTHLY));
    }
}
