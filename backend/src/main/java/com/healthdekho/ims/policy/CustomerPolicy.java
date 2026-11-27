package com.healthdekho.ims.policy;

import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.PremiumFrequency;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Maps the {@code customer_policies} table. {@code created_at} is filled by its database default. */
@Entity
@Table(name = "customer_policies")
public class CustomerPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_number", nullable = false)
    private String policyNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, updatable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private InsuranceProduct product;

    @Column(name = "policy_start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "policy_maturity_date", nullable = false)
    private LocalDate maturityDate;

    @Column(name = "policy_term_years", nullable = false)
    private int policyTermYears;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "premium_frequency", nullable = false)
    private PremiumFrequency premiumFrequency;

    @Column(name = "premium_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal premiumAmount;

    @Column(name = "sum_insured", nullable = false, precision = 15, scale = 2)
    private BigDecimal sumInsured;

    @Column(name = "total_premium_payable", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPremiumPayable;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "policy_status")
    private PolicyStatus status;

    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("installmentNumber ASC")
    private List<PremiumInstallment> installments = new ArrayList<>();

    protected CustomerPolicy() {
    }

    public CustomerPolicy(String policyNumber, Customer customer, InsuranceProduct product, LocalDate startDate,
                          LocalDate maturityDate, BigDecimal totalPremiumPayable) {
        this.policyNumber = policyNumber;
        this.customer = customer;
        this.product = product;
        this.startDate = startDate;
        this.maturityDate = maturityDate;
        // The commercial terms are copied from the product so later catalogue changes never alter an issued policy.
        this.policyTermYears = product.getPolicyTermYears();
        this.premiumFrequency = product.getPremiumFrequency();
        this.premiumAmount = product.getPremiumAmount();
        this.sumInsured = product.getSumInsured();
        this.totalPremiumPayable = totalPremiumPayable;
        this.status = PolicyStatus.ACTIVE;
    }

    public void addInstallment(PremiumInstallment installment) {
        installment.attachTo(this);
        installments.add(installment);
    }

    /** Sets the final policy identifier once the database has generated the policy_id it is built from. */
    void assignPolicyNumber(String policyNumber) {
        this.policyNumber = policyNumber;
    }

    public Long getPolicyId() {
        return policyId;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public Customer getCustomer() {
        return customer;
    }

    public InsuranceProduct getProduct() {
        return product;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public int getPolicyTermYears() {
        return policyTermYears;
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

    public BigDecimal getTotalPremiumPayable() {
        return totalPremiumPayable;
    }

    public PolicyStatus getStatus() {
        return status;
    }

    public List<PremiumInstallment> getInstallments() {
        return installments;
    }
}
