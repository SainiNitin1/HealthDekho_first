package com.healthdekho.ims.recommendation.ai;

import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.PremiumFrequency;
import java.math.BigDecimal;
import java.util.List;

/**
 * Ranks candidate products for a customer. The application owns this interface so the model
 * provider can be swapped or mocked; nothing outside this package depends on Spring AI.
 */
public interface RecommendationAdvisor {

    /**
     * @return picks in rank order, best first. The caller treats the result as untrusted and
     *         validates every product code against the candidates it supplied.
     * @throws AdvisorUnavailableException when no model is configured or the call fails
     */
    List<Pick> rank(CustomerNeeds needs, List<ProductCandidate> candidates, int maxPicks);

    /** What the model is told about the customer. Deliberately no name, e-mail, phone or exact birth date. */
    record CustomerNeeds(int age, String insuranceGoals, Integer preferredTermMonths,
                         PolicyType preferredPolicyType) {
    }

    record ProductCandidate(String productCode, String policyName, PolicyType policyType, int termMonths,
                            PremiumFrequency premiumFrequency, BigDecimal premiumAmount, BigDecimal sumInsured,
                            int minEntryAge, int maxEntryAge) {

        public static ProductCandidate from(InsuranceProduct product) {
            return new ProductCandidate(product.getProductCode(), product.getPolicyName(), product.getPolicyType(),
                    product.getTermMonths(), product.getPremiumFrequency(), product.getPremiumAmount(),
                    product.getSumInsured(), product.getMinEntryAge(), product.getMaxEntryAge());
        }
    }

    /** One ranked suggestion. {@code suitability} is free text from the model until the service normalises it. */
    record Pick(String productCode, String suitability, String reason) {
    }

    class AdvisorUnavailableException extends RuntimeException {
        public AdvisorUnavailableException(String message) {
            super(message);
        }

        public AdvisorUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
