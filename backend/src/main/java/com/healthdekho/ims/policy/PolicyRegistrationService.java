package com.healthdekho.ims.policy;

import com.healthdekho.ims.common.Ages;
import com.healthdekho.ims.common.BusinessRuleException;
import com.healthdekho.ims.common.ResourceNotFoundException;
import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.customer.CustomerResponse;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.policy.PolicyDtos.EligibilityIssue;
import com.healthdekho.ims.policy.PolicyDtos.PolicyDetailResponse;
import com.healthdekho.ims.policy.PolicyDtos.RegisterPolicyRequest;
import com.healthdekho.ims.policy.PolicyDtos.RegistrationPreviewResponse;
import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.InsuranceProductRepository;
import com.healthdekho.ims.product.ProductResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * FR-3: registers a customer for an insurance product. Every rule and every amount here is
 * deterministic; the AI recommendation only ever suggests which product to look at.
 */
@Service
public class PolicyRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(PolicyRegistrationService.class);
    private static final String DUPLICATE_MESSAGE = "You already hold a policy for this insurance product.";
    /** Policy identifiers follow the seed data: HDK-{year}-{1000 + policy_id}, e.g. HDK-2026-1001 for policy_id 1. */
    private static final String POLICY_NUMBER_FORMAT = "HDK-%d-%d";
    private static final long POLICY_NUMBER_BASE = 1000;

    /** A failed registration rule, with the HTTP status it maps to. */
    record RuleViolation(String code, String message, HttpStatus status) {
    }

    private final CustomerService customerService;
    private final InsuranceProductRepository productRepository;
    private final CustomerPolicyRepository policyRepository;
    private final PremiumCalculator calculator;
    private final Clock clock;

    public PolicyRegistrationService(CustomerService customerService, InsuranceProductRepository productRepository,
                                     CustomerPolicyRepository policyRepository, PremiumCalculator calculator,
                                     Clock clock) {
        this.customerService = customerService;
        this.productRepository = productRepository;
        this.policyRepository = policyRepository;
        this.calculator = calculator;
        this.clock = clock;
    }

    /** Pre-populates the registration form and reports, without saving anything, whether it would succeed. */
    @Transactional(readOnly = true)
    public RegistrationPreviewResponse preview(Long customerId, String productCode, LocalDate requestedStartDate) {
        Customer customer = customerService.requireCustomer(customerId);
        InsuranceProduct product = findProduct(productCode);
        LocalDate today = LocalDate.now(clock);
        LocalDate startDate = requestedStartDate != null ? requestedStartDate : today;

        List<RuleViolation> violations = evaluate(customer, product, startDate, today);
        int ageAtStart = Ages.at(customer.getDateOfBirth(), startDate);
        boolean calculable = isWellFormed(product);

        return new RegistrationPreviewResponse(
                CustomerResponse.from(customer, Ages.at(customer.getDateOfBirth(), today)),
                ProductResponse.from(product, product.acceptsEntryAge(ageAtStart)),
                startDate,
                ageAtStart,
                calculable ? calculator.maturityDate(startDate, product.getTermMonths()) : null,
                calculable ? calculator.installmentCount(product.getTermMonths(), product.getPremiumFrequency()) : null,
                calculable ? calculator.totalPremiumPayable(product.getPremiumAmount(), product.getTermMonths(),
                        product.getPremiumFrequency()) : null,
                violations.isEmpty(),
                violations.stream().map(v -> new EligibilityIssue(v.code(), v.message())).toList());
    }

    /**
     * Validates, calculates and saves the policy with its full premium schedule in one transaction:
     * either the policy and every installment are stored, or nothing is.
     */
    @Transactional
    public PolicyDetailResponse register(Long customerId, RegisterPolicyRequest request) {
        Customer customer = customerService.requireCustomer(customerId);
        InsuranceProduct product = findProduct(request.productCode());
        LocalDate today = LocalDate.now(clock);
        LocalDate startDate = request.startDate();

        evaluate(customer, product, startDate, today).stream().findFirst().ifPresent(violation -> {
            throw new BusinessRuleException(violation.code(), violation.message(), violation.status());
        });

        LocalDate maturityDate = calculator.maturityDate(startDate, product.getTermMonths());
        BigDecimal totalPremium = calculator.totalPremiumPayable(product.getPremiumAmount(), product.getTermMonths(),
                product.getPremiumFrequency());

        // policy_number is NOT NULL and UNIQUE, so the row is inserted with a one-off placeholder and the real
        // identifier is set in the same transaction once the database has generated policy_id.
        CustomerPolicy policy = new CustomerPolicy(UUID.randomUUID().toString(), customer, product, startDate,
                maturityDate, totalPremium);
        calculator.schedule(startDate, product.getPremiumAmount(), product.getTermMonths(),
                        product.getPremiumFrequency())
                .forEach(item -> policy.addInstallment(new PremiumInstallment(item.number(), item.dueDate(),
                        item.gracePeriodEndDate(), item.amount())));

        CustomerPolicy saved;
        try {
            saved = policyRepository.saveAndFlush(policy);
        } catch (DataIntegrityViolationException ex) {
            // Two simultaneous submissions: the unique (customer, product) constraint is the final arbiter.
            throw new BusinessRuleException("DUPLICATE_POLICY", DUPLICATE_MESSAGE, HttpStatus.CONFLICT);
        }
        String policyNumber = POLICY_NUMBER_FORMAT.formatted(today.getYear(), POLICY_NUMBER_BASE + saved.getPolicyId());
        saved.assignPolicyNumber(policyNumber);
        policyRepository.flush();

        log.info("Registered policy {} for customer {} on product {}", policyNumber, customerId,
                product.getProductCode());
        if (request.recommendationItemId() != null) {
            // policy_recommendations has no column for this, so the link is kept in the application log.
            log.info("Policy {} was registered from recommendation {}", policyNumber, request.recommendationItemId());
        }
        return PolicyDetailResponse.from(saved);
    }

    /** All registration rules, in the order they are reported. An empty list means the registration may proceed. */
    List<RuleViolation> evaluate(Customer customer, InsuranceProduct product, LocalDate startDate, LocalDate today) {
        List<RuleViolation> violations = new ArrayList<>();
        if (!product.isActive()) {
            violations.add(unprocessable("PRODUCT_INACTIVE", "This insurance product is no longer offered."));
        }
        if (!isWellFormed(product)) {
            violations.add(unprocessable("PRODUCT_MISCONFIGURED",
                    "This insurance product cannot be registered right now. Please contact support."));
        }
        if (customer.getDateOfBirth().isAfter(today)) {
            violations.add(unprocessable("INVALID_DATE_OF_BIRTH", "The date of birth on your profile is in the future."));
        }
        if (startDate.isBefore(today)) {
            violations.add(unprocessable("START_DATE_IN_PAST", "The policy start date cannot be in the past."));
        }
        int ageAtStart = Ages.at(customer.getDateOfBirth(), startDate);
        if (!product.acceptsEntryAge(ageAtStart)) {
            violations.add(unprocessable("AGE_NOT_ELIGIBLE",
                    "Entry age for this product is %d to %d years; your age on the start date would be %d."
                            .formatted(product.getMinEntryAge(), product.getMaxEntryAge(), ageAtStart)));
        }
        if (policyRepository.existsByCustomerCustomerIdAndProductProductId(customer.getCustomerId(),
                product.getProductId())) {
            violations.add(new RuleViolation("DUPLICATE_POLICY", DUPLICATE_MESSAGE, HttpStatus.CONFLICT));
        }
        return violations;
    }

    private boolean isWellFormed(InsuranceProduct product) {
        return product.getPremiumAmount() != null && product.getPremiumAmount().signum() > 0
                && product.getSumInsured() != null && product.getSumInsured().signum() > 0
                && calculator.hasWholeInstallments(product.getTermMonths(), product.getPremiumFrequency());
    }

    private InsuranceProduct findProduct(String productCode) {
        return productRepository.findByProductCode(productCode == null ? "" : productCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Insurance product not found."));
    }

    private static RuleViolation unprocessable(String code, String message) {
        return new RuleViolation(code, message, HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
