package com.healthdekho.ims.product;

public enum PremiumFrequency {
    MONTHLY(1),
    QUARTERLY(3),
    HALF_YEARLY(6),
    YEARLY(12);

    private final int months;

    PremiumFrequency(int months) {
        this.months = months;
    }

    /** Months between two consecutive installments. */
    public int months() {
        return months;
    }
}
