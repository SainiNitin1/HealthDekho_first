package com.healthdekho.ims.recommendation;

import com.healthdekho.ims.common.Ages;
import com.healthdekho.ims.common.BusinessRuleException;
import com.healthdekho.ims.config.AppProperties;
import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.ProductResponse;
import com.healthdekho.ims.product.ProductService;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationItemResponse;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationRequest;
import com.healthdekho.ims.recommendation.RecommendationDtos.RecommendationResponse;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.CustomerNeeds;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.Pick;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.ProductCandidate;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * FR-2: recommends insurance products through Spring AI. The application decides which products
 * are candidates (active, not already held, age-eligible); the model only ranks them and explains
 * why. Every product code the model returns is checked against that candidate list before it is
 * stored or shown. If the model fails or times out, nothing is recommended and nothing is saved:
 * the customer is told to try again.
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    static final String AI_UNAVAILABLE_CODE = "AI_RECOMMENDATION_UNAVAILABLE";
    static final String AI_UNAVAILABLE_MESSAGE =
            "AI recommendations are unavailable right now. Please try again in a moment.";
    static final String NO_CANDIDATES_NOTICE =
            "There are no insurance products you are currently eligible for that you do not already hold.";
    private static final int MAX_REASON_LENGTH = 1000;

    private record ValidPick(InsuranceProduct product, Suitability suitability, String reason) {
    }

    private final CustomerService customerService;
    private final ProductService productService;
    private final PolicyRecommendationRepository recommendationRepository;
    private final RecommendationAdvisor advisor;
    private final ExecutorService executor;
    private final AppProperties.Ai settings;
    private final Clock clock;

    public RecommendationService(CustomerService customerService, ProductService productService,
                                 PolicyRecommendationRepository recommendationRepository,
                                 RecommendationAdvisor advisor,
                                 @Qualifier("recommendationExecutor") ExecutorService executor,
                                 AppProperties properties, Clock clock) {
        this.customerService = customerService;
        this.productService = productService;
        this.recommendationRepository = recommendationRepository;
        this.advisor = advisor;
        this.executor = executor;
        this.settings = properties.ai();
        this.clock = clock;
    }

    /**
     * Not transactional on purpose: the model call can take seconds and must not hold a database
     * connection. Reads happen first, the result is saved afterwards in its own transaction.
     *
     * @throws BusinessRuleException (503) when the model fails, times out or returns nothing usable
     */
    public RecommendationResponse recommend(Long customerId, RecommendationRequest request) {
        Customer customer = customerService.requireCustomer(customerId);
        LocalDate today = LocalDate.now(clock);
        LocalDate dateOfBirth = Optional.ofNullable(request.dateOfBirth()).orElse(customer.getDateOfBirth());
        int age = Ages.at(dateOfBirth, today);
        String goals = sanitize(request.insuranceGoals());

        List<InsuranceProduct> candidates = productService.unregisteredActiveProducts(customerId).stream()
                .filter(product -> product.acceptsEntryAge(age))
                .toList();
        if (candidates.isEmpty()) {
            return new RecommendationResponse(clock.instant(), age, goals, request.preferredTermMonths(),
                    request.preferredPolicyType(), null, null, NO_CANDIDATES_NOTICE, List.of());
        }

        CustomerNeeds needs = new CustomerNeeds(age, goals, request.preferredTermMonths(),
                request.preferredPolicyType());
        List<ProductCandidate> offered = candidates.stream().map(ProductCandidate::from).toList();
        Map<String, InsuranceProduct> byCode = candidates.stream()
                .collect(Collectors.toMap(InsuranceProduct::getProductCode, Function.identity()));
        int max = settings.maxRecommendations();

        List<ValidPick> picks = validate(askModel(needs, offered, max), byCode, max);
        if (picks.isEmpty()) {
            log.warn("AI recommendation returned no product from the offered list; nothing is recommended");
            throw unavailable();
        }

        // One policy_recommendations row per recommended product, saved in rank order in one transaction.
        List<PolicyRecommendation> rows = picks.stream()
                .map(pick -> new PolicyRecommendation(customer, pick.product(), goals, age, pick.reason(),
                        pick.suitability().name(), settings.modelName()))
                .toList();
        List<PolicyRecommendation> saved = recommendationRepository.saveAll(rows);
        return toResponse(saved, request, age, goals);
    }

    /** Calls the model with a hard time limit. Any failure ends the request: no recommendation is made up. */
    private List<Pick> askModel(CustomerNeeds needs, List<ProductCandidate> offered, int max) {
        Future<List<Pick>> call = executor.submit(() -> advisor.rank(needs, offered, max));
        try {
            return call.get(settings.timeoutSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            call.cancel(true);
            log.warn("AI recommendation timed out after {}s", settings.timeoutSeconds());
        } catch (InterruptedException ex) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            log.warn("AI recommendation interrupted");
        } catch (ExecutionException ex) {
            log.warn("AI recommendation failed: {}", ex.getCause().getMessage());
        }
        throw unavailable();
    }

    private static BusinessRuleException unavailable() {
        return new BusinessRuleException(AI_UNAVAILABLE_CODE, AI_UNAVAILABLE_MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }

    /**
     * Keeps only picks that name a product the application offered, at most once each, capped at
     * {@code max}. A product the model invents, or one the customer cannot buy, never gets through.
     */
    static List<ValidPick> validate(List<Pick> picks, Map<String, InsuranceProduct> candidatesByCode, int max) {
        if (picks == null) {
            return List.of();
        }
        Map<String, ValidPick> accepted = new LinkedHashMap<>();
        for (Pick pick : picks) {
            if (pick == null || pick.productCode() == null || accepted.size() >= max) {
                continue;
            }
            String code = pick.productCode().trim();
            InsuranceProduct product = candidatesByCode.get(code);
            if (product == null) {
                log.warn("Rejecting recommended product code that was not offered: {}", code);
                continue;
            }
            accepted.putIfAbsent(code, new ValidPick(product, Suitability.parseOrMedium(pick.suitability()),
                    cleanReason(pick.reason(), product)));
        }
        return new ArrayList<>(accepted.values());
    }

    private static String cleanReason(String reason, InsuranceProduct product) {
        if (reason == null || reason.isBlank()) {
            return "%s matches the preferences you shared.".formatted(product.getPolicyName());
        }
        String trimmed = reason.strip();
        return trimmed.length() <= MAX_REASON_LENGTH ? trimmed : trimmed.substring(0, MAX_REASON_LENGTH);
    }

    /** Removes characters that have no place in a goals sentence before it is stored or sent to the model. */
    static String sanitize(String goals) {
        if (goals == null || goals.isBlank()) {
            return null;
        }
        String cleaned = goals.replaceAll("[{}<>\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip();
        return cleaned.isEmpty() ? null : cleaned;
    }

    /** The rank is the position in the saved list; recommendationItemId is the row's recommendation_id. */
    private RecommendationResponse toResponse(List<PolicyRecommendation> saved, RecommendationRequest request, int age,
                                              String goals) {
        List<RecommendationItemResponse> items = new ArrayList<>();
        for (int index = 0; index < saved.size(); index++) {
            PolicyRecommendation row = saved.get(index);
            items.add(new RecommendationItemResponse(row.getRecommendationId(), index + 1,
                    ProductResponse.from(row.getProduct(), true),
                    Suitability.parseOrMedium(row.getSuitabilityDescription()), row.getRecommendationReason()));
        }
        return new RecommendationResponse(clock.instant(), age, goals, request.preferredTermMonths(),
                request.preferredPolicyType(), settings.modelName(), settings.promptVersion(), null, items);
    }
}
