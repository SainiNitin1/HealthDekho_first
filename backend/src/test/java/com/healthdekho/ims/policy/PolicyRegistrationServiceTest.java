package com.healthdekho.ims.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.healthdekho.ims.TestData;
import com.healthdekho.ims.common.BusinessRuleException;
import com.healthdekho.ims.common.ResourceNotFoundException;
import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.policy.PolicyDtos.PolicyDetailResponse;
import com.healthdekho.ims.policy.PolicyDtos.RegisterPolicyRequest;
import com.healthdekho.ims.policy.PolicyDtos.RegistrationPreviewResponse;
import com.healthdekho.ims.product.InsuranceProduct;
import com.healthdekho.ims.product.InsuranceProductRepository;
import com.healthdekho.ims.product.PolicyType;
import com.healthdekho.ims.product.PremiumFrequency;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PolicyRegistrationServiceTest {

    @Mock
    private CustomerService customerService;
    @Mock
    private InsuranceProductRepository productRepository;
    @Mock
    private CustomerPolicyRepository policyRepository;

    private PolicyRegistrationService service;
    private final Customer customer = TestData.customer();

    @BeforeEach
    void setUp() {
        service = new PolicyRegistrationService(customerService, productRepository, policyRepository,
                new PremiumCalculator(), TestData.CLOCK);
        when(customerService.requireCustomer(1L)).thenReturn(customer);
        // Saving assigns policy_id the way the database identity column would: the next id after the 3 seeded policies.
        when(policyRepository.saveAndFlush(any(CustomerPolicy.class))).thenAnswer(call -> {
            CustomerPolicy policy = call.getArgument(0);
            ReflectionTestUtils.setField(policy, "policyId", 4L);
            return policy;
        });
    }

    private void offer(InsuranceProduct product) {
        when(productRepository.findByProductCode(product.getProductCode())).thenReturn(Optional.of(product));
    }

    @Test
    @DisplayName("REG-09 Registration saves the policy with calculated values and full schedule")
    void registersPolicyWithCalculatedValuesAndFullSchedule() {
        offer(TestData.life());

        PolicyDetailResponse result = service.register(1L,
                new RegisterPolicyRequest("LIFE001", TestData.TODAY, null));

        assertThat(result.policy().policyNumber()).isEqualTo("HDK-2026-1004");
        assertThat(result.policy().status()).isEqualTo(PolicyStatus.ACTIVE);
        assertThat(result.policy().termMonths()).isEqualTo(120);
        assertThat(result.policy().maturityDate()).isEqualTo(LocalDate.of(2036, 11, 25));
        assertThat(result.policy().totalPremiumPayable()).isEqualByComparingTo("102000.00");
        assertThat(result.installmentCount()).isEqualTo(120);
        assertThat(result.installments().get(0).dueDate()).isEqualTo(TestData.TODAY);
        assertThat(result.installments().get(0).paymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(result.installments().get(1).dueDate()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(result.installments().get(1).gracePeriodEndDate()).isEqualTo(LocalDate.of(2027, 1, 26));

        ArgumentCaptor<CustomerPolicy> saved = ArgumentCaptor.forClass(CustomerPolicy.class);
        verify(policyRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getInstallments()).hasSize(120);
        assertThat(saved.getValue().getPolicyTermYears()).isEqualTo(10);
    }

    @Test
    @DisplayName("REG-10 Start date in the past is rejected")
    void rejectsStartDateInThePast() {
        offer(TestData.life());
        assertRejected(new RegisterPolicyRequest("LIFE001", TestData.TODAY.minusDays(1), null),
                "START_DATE_IN_PAST", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    @DisplayName("REG-11 Inactive product cannot be registered")
    void rejectsInactiveProduct() {
        offer(TestData.product(5L, "HEALTH000", PolicyType.HEALTH, 1, PremiumFrequency.YEARLY, "9000.00", 18,
                65, false));
        assertRejected(new RegisterPolicyRequest("HEALTH000", TestData.TODAY, null),
                "PRODUCT_INACTIVE", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    @DisplayName("REG-12 Customer outside min/max entry age is rejected")
    void rejectsCustomerOutsideEntryAge() {
        offer(TestData.product(6L, "HEALTH003", PolicyType.HEALTH, 1, PremiumFrequency.HALF_YEARLY,
                "14000.00", 50, 75, true));
        assertRejected(new RegisterPolicyRequest("HEALTH003", TestData.TODAY, null),
                "AGE_NOT_ELIGIBLE", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    @DisplayName("REG-13 Entry age is measured on the policy start date")
    void ageIsMeasuredOnTheStartDateNotToday() {
        // Aged 36 today; a product for ages 37-60 opens up once the start date passes the next birthday.
        InsuranceProduct product = TestData.product(7L, "LIFE-X", PolicyType.LIFE, 1, PremiumFrequency.YEARLY,
                "100.00", 37, 60, true);
        offer(product);

        assertRejected(new RegisterPolicyRequest("LIFE-X", TestData.TODAY, null),
                "AGE_NOT_ELIGIBLE", HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(service.register(1L, new RegisterPolicyRequest("LIFE-X", LocalDate.of(2027, 5, 15), null)))
                .isNotNull();
    }

    @Test
    @DisplayName("REG-14 Duplicate registration is rejected with 409")
    void rejectsDuplicateRegistration() {
        offer(TestData.life());
        when(policyRepository.existsByCustomerCustomerIdAndProductProductId(1L, 1L)).thenReturn(true);
        assertRejected(new RegisterPolicyRequest("LIFE001", TestData.TODAY, null),
                "DUPLICATE_POLICY", HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("REG-15 Concurrent duplicate caught by the database is reported as 409")
    void concurrentDuplicateCaughtByDatabaseConstraintIsReportedAsConflict() {
        offer(TestData.life());
        when(policyRepository.saveAndFlush(any(CustomerPolicy.class)))
                .thenThrow(new DataIntegrityViolationException("uk_customer_product"));

        assertThatThrownBy(() -> service.register(1L,
                new RegisterPolicyRequest("LIFE001", TestData.TODAY, null)))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo("DUPLICATE_POLICY");
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    @DisplayName("REG-16 Product with inconsistent term and frequency is rejected")
    void rejectsProductWhoseTermIsNotAWholeNumberOfPremiumPeriods() {
        // A term of 0 years cannot be split into any premium periods.
        offer(TestData.product(8L, "LIFE-BAD", PolicyType.LIFE, 0, PremiumFrequency.QUARTERLY, "100.00", 18, 60,
                true));
        assertRejected(new RegisterPolicyRequest("LIFE-BAD", TestData.TODAY, null),
                "PRODUCT_MISCONFIGURED", HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    @DisplayName("REG-17 Unknown product code is not found")
    void unknownProductIsNotFound() {
        when(productRepository.findByProductCode("NOPE")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.register(1L, new RegisterPolicyRequest("NOPE", TestData.TODAY, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("REG-18 Registration form is pre-populated with calculated fields, nothing saved")
    void previewPrePopulatesCalculatedFieldsWithoutSaving() {
        offer(TestData.life());

        RegistrationPreviewResponse preview = service.preview(1L, "LIFE001", null);

        assertThat(preview.eligible()).isTrue();
        assertThat(preview.issues()).isEmpty();
        assertThat(preview.startDate()).isEqualTo(TestData.TODAY);
        assertThat(preview.ageAtStart()).isEqualTo(36);
        assertThat(preview.installmentCount()).isEqualTo(120);
        assertThat(preview.totalPremiumPayable()).isEqualByComparingTo("102000.00");
        assertThat(preview.maturityDate()).isEqualTo(LocalDate.of(2036, 11, 25));
        assertThat(preview.customer().fullName()).isEqualTo("Rahul Sharma");
        verify(policyRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("REG-19 Registration form lists every failed validation")
    void previewListsEveryFailedRule() {
        offer(TestData.product(6L, "HEALTH003", PolicyType.HEALTH, 1, PremiumFrequency.HALF_YEARLY,
                "14000.00", 50, 75, true));
        when(policyRepository.existsByCustomerCustomerIdAndProductProductId(anyLong(), anyLong())).thenReturn(true);

        RegistrationPreviewResponse preview = service.preview(1L, "HEALTH003", TestData.TODAY.minusDays(3));

        assertThat(preview.eligible()).isFalse();
        assertThat(preview.issues()).extracting("code")
                .containsExactly("START_DATE_IN_PAST", "AGE_NOT_ELIGIBLE", "DUPLICATE_POLICY");
    }

    private void assertRejected(RegisterPolicyRequest request, String code, HttpStatus status) {
        assertThatThrownBy(() -> service.register(1L, request))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(code);
                    assertThat(ex.getStatus()).isEqualTo(status);
                });
        verify(policyRepository, never()).saveAndFlush(any());
    }
}
