package com.healthdekho.ims;

import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.PremiumFrequency;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Fixtures matching the seed data (customers and insurance_products from data_1.sql). */
public final class TestData {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    public static final LocalDate TODAY = LocalDate.of(2026, 11, 26);
    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T06:00:00Z"), ZONE);

    private TestData() {
    }

    /** Rahul Sharma, born 1990-05-15: aged 36 on {@link #TODAY}. */
    public static Customer customer() {
        return new Customer(1L, "Rahul Sharma", LocalDate.of(1990, 5, 15), "rahul@gmail.com", "9876543210", "Delhi");
    }

    public static InsuranceProduct product(long id, String code, PolicyType type, int termYears,
                                           PremiumFrequency frequency, String premium, int minAge, int maxAge,
                                           boolean active) {
        return new InsuranceProduct(id, code, "Product " + code, type, termYears, frequency,
                new BigDecimal(premium), new BigDecimal("1000000.00"), minAge, maxAge, active);
    }

    /** LIFE001: 10 years, 850.00 monthly, ages 18-60. */
    public static InsuranceProduct life() {
        return product(1L, "LIFE001", PolicyType.LIFE, 10, PremiumFrequency.MONTHLY, "850.00", 18, 60, true);
    }

    /** HEALTH001: 5 years, 1200.00 monthly, ages 18-65. */
    public static InsuranceProduct health() {
        return product(2L, "HEALTH001", PolicyType.HEALTH, 5, PremiumFrequency.MONTHLY, "1200.00", 18, 65, true);
    }

    /** MOTOR001: 1 year, 1500.00 monthly, ages 18-80. */
    public static InsuranceProduct motor() {
        return product(3L, "MOTOR001", PolicyType.MOTOR, 1, PremiumFrequency.MONTHLY, "1500.00", 18, 80, true);
    }
}
