package com.healthdekho.ims.product;

import java.math.BigDecimal;

public record ProductResponse(
        String productCode,
        String policyName,
        PolicyType policyType,
        int termMonths,
        PremiumFrequency premiumFrequency,
        BigDecimal premiumAmount,
        BigDecimal sumInsured,
        int minEntryAge,
        int maxEntryAge,
        boolean ageEligible) {

    public static ProductResponse from(InsuranceProduct product, boolean ageEligible) {
        return new ProductResponse(product.getProductCode(), product.getPolicyName(), product.getPolicyType(),
                product.getTermMonths(), product.getPremiumFrequency(), product.getPremiumAmount(),
                product.getSumInsured(), product.getMinEntryAge(), product.getMaxEntryAge(), ageEligible);
    }
}
