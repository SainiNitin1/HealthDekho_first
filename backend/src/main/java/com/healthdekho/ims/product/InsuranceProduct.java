package com.healthdekho.ims.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Maps the {@code insurance_products} table. */
@Entity
@Table(name = "insurance_products")
public class InsuranceProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "product_code", nullable = false)
    private String productCode;

    @Column(name = "policy_name", nullable = false)
    private String policyName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "policy_type", nullable = false)
    private PolicyType policyType;

    @Column(name = "policy_term_years", nullable = false)
    private int policyTermYears;

    @Column(name = "sum_insured", nullable = false, precision = 15, scale = 2)
    private BigDecimal sumInsured;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "premium_frequency", nullable = false)
    private PremiumFrequency premiumFrequency;

    @Column(name = "premium_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal premiumAmount;

    @Column(name = "min_entry_age")
    private int minEntryAge;

    @Column(name = "max_entry_age")
    private int maxEntryAge;

    @Column(name = "active")
    private boolean active;

    protected InsuranceProduct() {
    }

    public InsuranceProduct(Long productId, String productCode, String policyName, PolicyType policyType,
                            int policyTermYears, PremiumFrequency premiumFrequency, BigDecimal premiumAmount,
                            BigDecimal sumInsured, int minEntryAge, int maxEntryAge, boolean active) {
        this.productId = productId;
        this.productCode = productCode;
        this.policyName = policyName;
        this.policyType = policyType;
        this.policyTermYears = policyTermYears;
        this.premiumFrequency = premiumFrequency;
        this.premiumAmount = premiumAmount;
        this.sumInsured = sumInsured;
        this.minEntryAge = minEntryAge;
        this.maxEntryAge = maxEntryAge;
        this.active = active;
    }

    public boolean acceptsEntryAge(int age) {
        return age >= minEntryAge && age <= maxEntryAge;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getPolicyName() {
        return policyName;
    }

    public PolicyType getPolicyType() {
        return policyType;
    }

    public int getPolicyTermYears() {
        return policyTermYears;
    }

    /** The term in months, which the premium arithmetic works in (policy_term_years x 12). */
    public int getTermMonths() {
        return policyTermYears * 12;
    }

    public PremiumFrequency getPremiumFrequency() {
        return premiumFrequency;
    }

    public BigDecimal getPremiumAmount() {
        return premiumAmount;
    }

    public BigDecimal getSumInsured() {
        return sumInsured;
    }

    public int getMinEntryAge() {
        return minEntryAge;
    }

    public int getMaxEntryAge() {
        return maxEntryAge;
    }

    public boolean isActive() {
        return active;
    }
}
