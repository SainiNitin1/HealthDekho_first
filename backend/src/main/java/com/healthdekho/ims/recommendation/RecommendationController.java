package com.healthdekho.ims.recommendation;

import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationRequest;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationResponse;
import com.healthdekho.ims.security.CurrentCustomer;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping
    public RecommendationResponse recommend(@AuthenticationPrincipal Jwt jwt,
                                            @Valid @RequestBody RecommendationRequest request) {
        return recommendationService.recommend(CurrentCustomer.id(jwt), request);
    }
}
