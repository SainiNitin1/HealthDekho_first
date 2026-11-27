package com.healthdekho.ims.policy;

import com.healthdekho.ims.customer.CustomerResponse;
import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.PremiumFrequency;
import com.healthdekho.ims.product.ProductResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Request and response records for the policy endpoints. JPA entities never leave the service layer. */
public final class PolicyDtos {

    private PolicyDtos() {
    }

    public record RegisterPolicyRequest(
            @NotBlank(message = "Product code is required.") @Size(max = 30) String productCode,
            @NotNull(message = "Start date is required.") LocalDate startDate,
            @Positive Long recommendationItemId) {
    }

    public record PolicyResponse(
            String policyNumber,
            String productCode,
            String policyName,
            PolicyType policyType,
            int termMonths,
            LocalDate startDate,
            LocalDate maturityDate,
            PremiumFrequency premiumFrequency,
            BigDecimal premiumAmount,
            BigDecimal sumInsured,
            BigDecimal totalPremiumPayable,
            PolicyStatus status) {

        public static PolicyResponse from(CustomerPolicy policy) {
            // termMonths is derived from the policy's own policy_term_years, so the API keeps its shape.
            return new PolicyResponse(policy.getPolicyNumber(), policy.getProduct().getProductCode(),
                    policy.getProduct().getPolicyName(), policy.getProduct().getPolicyType(),
                    policy.getPolicyTermYears() * 12,
                    policy.getStartDate(),
                    policy.getMaturityDate(), policy.getPremiumFrequency(), policy.getPremiumAmount(),
                    policy.getSumInsured(), policy.getTotalPremiumPayable(), policy.getStatus());
        }
    }

    public record InstallmentResponse(
            int installmentNumber,
            LocalDate dueDate,
            LocalDate gracePeriodEndDate,
            BigDecimal scheduledAmount,
            BigDecimal paidAmount,
            PaymentStatus paymentStatus) {

        /** scheduledAmount and paidAmount come from the premium_amount and amount_paid columns. */
        public static InstallmentResponse from(PremiumInstallment installment) {
            return new InstallmentResponse(installment.getInstallmentNumber(), installment.getDueDate(),
                    installment.getGracePeriodEndDate(), installment.getPremiumAmount(),
                    installment.getAmountPaid(), installment.getPaymentStatus());
        }
    }

    public record PolicyDetailResponse(PolicyResponse policy, int installmentCount,
                                       List<InstallmentResponse> installments) {

        public static PolicyDetailResponse from(CustomerPolicy policy) {
            List<InstallmentResponse> installments = policy.getInstallments().stream()
                    .map(InstallmentResponse::from)
                    .toList();
            return new PolicyDetailResponse(PolicyResponse.from(policy), installments.size(), installments);
        }
    }

    public record EligibilityIssue(String code, String message) {
    }

    /**
     * Everything the registration form shows before the customer confirms. The calculated fields are
     * null when the product itself is misconfigured and nothing can be calculated.
     */
    public record RegistrationPreviewResponse(
            CustomerResponse customer,
            ProductResponse product,
            LocalDate startDate,
            int ageAtStart,
            LocalDate maturityDate,
            Integer installmentCount,
            BigDecimal totalPremiumPayable,
            boolean eligible,
            List<EligibilityIssue> issues) {
    }
}
