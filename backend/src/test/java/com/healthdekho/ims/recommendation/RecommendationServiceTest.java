package com.healthdekho.ims.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.healthdekho.ims.TestData;
import com.healthdekho.ims.common.BusinessRuleException;
import com.healthdekho.ims.config.AppProperties;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.PremiumFrequency;
import com.healthdekho.ims.product.ProductService;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationRequest;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationResponse;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.AdvisorUnavailableException;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.CustomerNeeds;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.Pick;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.ProductCandidate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecommendationServiceTest {

    private static final RecommendationRequest REQUEST =
            new RecommendationRequest(null, "save for {my} child's <education>", 120, PolicyType.LIFE);

    @Mock
    private CustomerService customerService;
    @Mock
    private ProductService productService;
    @Mock
    private PolicyRecommendationRepository recommendationRepository;
    @Mock
    private RecommendationAdvisor advisor;

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private RecommendationService service;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties("Asia/Kolkata",
                new AppProperties.Security(new AppProperties.Jwt("x".repeat(32), 60),
                        List.of(new AppProperties.CustomerCredential("rahul@gmail.com", "{noop}unused"))),
                new AppProperties.Ai("test-model", "v-test", "rec-v1", 1, 2));
        service = new RecommendationService(customerService, productService, recommendationRepository,
                advisor, executor, properties, TestData.CLOCK);

        when(customerService.requireCustomer(1L)).thenReturn(TestData.customer());
        // The customer is 36: the 50-75 product must never be offered to the model or recommended.
        when(productService.unregisteredActiveProducts(1L)).thenReturn(List.of(
                TestData.health(), TestData.life(), TestData.motor(),
                TestData.product(6L, "HEALTH003", PolicyType.HEALTH, 1, PremiumFrequency.HALF_YEARLY,
                        "14000.00", 50, 75, true)));
        when(recommendationRepository.saveAll(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        executor.close();
    }

    @Test
    @DisplayName("AI-01 Recommendations are saved with reason, suitability and model metadata")
    void storesAndReturnsTheModelsRankingWithAuditFields() {
        when(advisor.rank(any(), any(), anyInt())).thenReturn(List.of(
                new Pick("LIFE001", "high", "Protects your family over ten years."),
                new Pick("MOTOR001", "MEDIUM", "Covers your vehicle for a year.")));

        RecommendationResponse response = service.recommend(1L, REQUEST);

        assertThat(response.modelName()).isEqualTo("test-model");
        assertThat(response.notice()).isNull();
        assertThat(response.calculatedAge()).isEqualTo(36);
        assertThat(response.recommendations()).extracting(item -> item.product().productCode())
                .containsExactly("LIFE001", "MOTOR001");
        assertThat(response.recommendations().get(0).suitability()).isEqualTo(Suitability.HIGH);
        assertThat(response.recommendations().get(0).rank()).isEqualTo(1);
        assertThat(response.recommendations().get(1).rank()).isEqualTo(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PolicyRecommendation>> saved = ArgumentCaptor.forClass(List.class);
        verify(recommendationRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(2);
        PolicyRecommendation first = saved.getValue().get(0);
        assertThat(first.getProduct().getProductCode()).isEqualTo("LIFE001");
        assertThat(first.getCustomerAge()).isEqualTo(36);
        assertThat(first.getCustomerGoal()).isEqualTo("save for my child's education");
        assertThat(first.getRecommendationReason()).isEqualTo("Protects your family over ten years.");
        assertThat(first.getSuitabilityDescription()).isEqualTo("HIGH");
        assertThat(first.getAiModel()).isEqualTo("test-model");
    }

    @Test
    @DisplayName("AI-02 Only active, unregistered, age-eligible database products are sent to Spring AI")
    void modelSeesOnlyEligibleCandidatesAndNoPersonalDetails() {
        when(advisor.rank(any(), any(), anyInt())).thenReturn(List.of(new Pick("LIFE001", "HIGH", "ok")));

        service.recommend(1L, REQUEST);

        ArgumentCaptor<CustomerNeeds> needs = ArgumentCaptor.forClass(CustomerNeeds.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ProductCandidate>> offered = ArgumentCaptor.forClass(List.class);
        verify(advisor).rank(needs.capture(), offered.capture(), anyInt());
        assertThat(offered.getValue()).extracting(ProductCandidate::productCode)
                .containsExactlyInAnyOrder("HEALTH001", "LIFE001", "MOTOR001");
        assertThat(needs.getValue().age()).isEqualTo(36);
        assertThat(needs.getValue().insuranceGoals()).isEqualTo("save for my child's education");
    }

    @Test
    @DisplayName("AI-03 Product codes the model returns are validated; unknown ones are rejected")
    void discardsInventedIneligibleAndDuplicateProductsAndCapsTheList() {
        when(advisor.rank(any(), any(), anyInt())).thenReturn(List.of(
                new Pick("MADE-UP", "HIGH", "does not exist"),
                new Pick("HEALTH003", "HIGH", "not age-eligible"),
                new Pick("LIFE001", "excellent", null),
                new Pick("LIFE001", "LOW", "duplicate"),
                new Pick("MOTOR001", "LOW", "x".repeat(1500)),
                new Pick("HEALTH001", "LOW", "over the cap of two")));

        RecommendationResponse response = service.recommend(1L, REQUEST);

        assertThat(response.recommendations()).extracting(item -> item.product().productCode())
                .containsExactly("LIFE001", "MOTOR001");
        assertThat(response.recommendations().get(0).suitability()).isEqualTo(Suitability.MEDIUM);
        assertThat(response.recommendations().get(0).reason()).isNotBlank();
        assertThat(response.recommendations().get(1).reason()).hasSize(1000);
    }

    @Test
    @DisplayName("AI-04 AI failure: no recommendation is shown or saved, the customer may retry")
    void modelFailureGivesARetryableErrorAndSavesNothing() {
        when(advisor.rank(any(), any(), anyInt())).thenThrow(new AdvisorUnavailableException("down"));

        assertUnavailable();
    }

    @Test
    @DisplayName("AI-05 Only unknown product codes returned: nothing is recommended or saved")
    void onlyUnknownProductCodesGiveNoRecommendation() {
        when(advisor.rank(any(), any(), anyInt())).thenReturn(List.of(new Pick("MADE-UP", "HIGH", "nope")));

        assertUnavailable();
    }

    @Test
    @DisplayName("AI-06 AI timeout: no fabricated recommendation is displayed")
    void timeoutGivesARetryableErrorAndSavesNothing() {
        when(advisor.rank(any(), any(), anyInt())).thenAnswer(call -> {
            Thread.sleep(5_000);
            return List.of(new Pick("LIFE001", "HIGH", "too late"));
        });

        assertUnavailable();
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> service.recommend(1L, REQUEST))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(ex.getCode()).isEqualTo(RecommendationService.AI_UNAVAILABLE_CODE);
                });
        verify(recommendationRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("AI-07 No eligible products: the model is not called")
    void reportsWhenThereIsNothingToRecommend() {
        when(productService.unregisteredActiveProducts(1L)).thenReturn(List.of());

        RecommendationResponse response = service.recommend(1L, REQUEST);

        assertThat(response.recommendations()).isEmpty();
        assertThat(response.notice()).isEqualTo(RecommendationService.NO_CANDIDATES_NOTICE);
        verify(advisor, never()).rank(any(), any(), anyInt());
        verify(recommendationRepository, never()).saveAll(any());
    }
}
