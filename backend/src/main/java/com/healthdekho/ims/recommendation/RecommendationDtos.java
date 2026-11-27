package com.healthdekho.ims.recommendation;

import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.ProductResponse;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class RecommendationDtos {

    private RecommendationDtos() {
    }

    public record RecommendationRequest(
            @PastOrPresent(message = "Date of birth cannot be in the future.") LocalDate dateOfBirth,
            @Size(max = 500, message = "Goals can be at most 500 characters.") String insuranceGoals,
            @Min(value = 1, message = "Preferred term must be at least 1 month.")
            @Max(value = 600, message = "Preferred term can be at most 600 months.") Integer preferredTermMonths,
            PolicyType preferredPolicyType) {

        @AssertTrue(message = "Tell us at least one of: your goals, a preferred term, or a preferred policy type.")
        public boolean isAnyPreferenceGiven() {
            return (insuranceGoals != null && !insuranceGoals.isBlank())
                    || preferredTermMonths != null
                    || preferredPolicyType != null;
        }
    }

    /** recommendationItemId is the saved policy_recommendations.recommendation_id. */
    public record RecommendationItemResponse(
            Long recommendationItemId,
            int rank,
            ProductResponse product,
            Suitability suitability,
            String reason) {
    }

    public record RecommendationResponse(
            Instant requestedAt,
            int calculatedAge,
            String insuranceGoals,
            Integer preferredTermMonths,
            PolicyType preferredPolicyType,
            String modelName,
            String promptVersion,
            String notice,
            List<RecommendationItemResponse> recommendations) {
    }
}
