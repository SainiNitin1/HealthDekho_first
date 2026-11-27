package com.healthdekho.ims;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.AdvisorUnavailableException;
import com.healthdekho.ims.recommendation.ai.RecommendationAdvisor.Pick;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Drives the real application (Flyway schema and seed data, security, JSON) end to end on the seed data
 * from data_1.sql. The chat model is replaced by a mock, so no test calls a real model.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final String RAHUL = "rahul@gmail.com";
    private static final String PRIYA = "priya@gmail.com";
    private static final String AMIT = "amit@gmail.com";
    private static final String NEHA = "neha@gmail.com";
    private static final String VIKAS = "vikas@gmail.com";
    private static final LocalDate NEHA_DATE_OF_BIRTH = LocalDate.of(1992, 11, 25);

    /** A fresh password per run: tests never depend on, or contain, the configured demo password. */
    private static final String PASSWORD = UUID.randomUUID().toString();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private RecommendationAdvisor advisor;

    /** Replaces the configured customer credentials with this run's password for every seeded customer. */
    @DynamicPropertySource
    static void customerCredentials(DynamicPropertyRegistry registry) {
        List<String> emails = List.of(RAHUL, PRIYA, AMIT, NEHA, VIKAS);
        for (int index = 0; index < emails.size(); index++) {
            String email = emails.get(index);
            String prefix = "app.security.customer-credentials[" + index + "]";
            registry.add(prefix + ".email", () -> email);
            registry.add(prefix + ".password-hash", () -> "{noop}" + PASSWORD);
        }
    }

    private String tokenFor(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asText();
    }

    @Test
    @DisplayName("AUTH-01 API calls without a token are denied")
    void apiRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/policies")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("AUTH-02 Invalid credentials return 401 with a generic error")
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", RAHUL, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("DASH-01 / DISC-01 Dashboard shows own policies and only active, unregistered products")
    void dashboardShowsOwnPoliciesAndOnlyUnregisteredActiveProducts() throws Exception {
        String token = tokenFor(PRIYA);

        mvc.perform(get("/api/customers/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Priya Verma"));

        mvc.perform(get("/api/policies").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].policyNumber").value("HDK-2026-1002"))
                .andExpect(jsonPath("$[0].termMonths").value(120))
                .andExpect(jsonPath("$[0].totalPremiumPayable").value(102000.00));

        mvc.perform(get("/api/products/available").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].productCode", hasItem("HEALTH001")))
                .andExpect(jsonPath("$[*].productCode", hasItem("MOTOR001")))
                .andExpect(jsonPath("$[*].productCode", hasItem("HEALTH002")))
                .andExpect(jsonPath("$[*].productCode", not(hasItem("LIFE001"))));
    }

    @Test
    @DisplayName("AUTH-03 / DASH-02 Another customer's policy is not accessible")
    void anotherCustomersPolicyLooksLikeItDoesNotExist() throws Exception {
        mvc.perform(get("/api/policies/HDK-2026-1001").header("Authorization", tokenFor(PRIYA)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/policies/HDK-2026-1001").header("Authorization", tokenFor(RAHUL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.installments", hasSize(60)));
    }

    @Test
    @DisplayName("REG-20 Register a policy end to end, then the duplicate returns 409")
    void registersAPolicyThenRefusesTheDuplicate() throws Exception {
        String token = tokenFor(RAHUL);
        String start = LocalDate.now(TestData.ZONE).plusDays(1).toString();

        mvc.perform(get("/api/products/LIFE001/registration-preview").param("startDate", start)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.installmentCount").value(120))
                .andExpect(jsonPath("$.totalPremiumPayable").value(102000.00));

        String request = json.writeValueAsString(Map.of("productCode", "LIFE001", "startDate", start));
        mvc.perform(post("/api/policies").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.policy.policyNumber", matchesPattern("HDK-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.policy.status").value("ACTIVE"))
                .andExpect(jsonPath("$.installmentCount").value(120))
                .andExpect(jsonPath("$.installments[0].dueDate").value(start))
                .andExpect(jsonPath("$.installments[*].paymentStatus", everyItem(org.hamcrest.Matchers.is("PENDING"))));

        mvc.perform(post("/api/policies").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_POLICY"));

        mvc.perform(get("/api/products/available").header("Authorization", token))
                .andExpect(jsonPath("$[*].productCode", not(hasItem("LIFE001"))));
    }

    @Test
    @DisplayName("REG-21 Past start date and missing mandatory fields are rejected")
    void registrationRejectsPastStartDateAndMissingFields() throws Exception {
        String token = tokenFor(NEHA);
        String yesterday = LocalDate.now(TestData.ZONE).minusDays(1).toString();

        mvc.perform(post("/api/policies").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("productCode", "LIFE001", "startDate", yesterday))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("START_DATE_IN_PAST"));

        mvc.perform(post("/api/policies").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(greaterThan(1))));
    }

    @Test
    @DisplayName("AI-08 Recommendation through the API is saved; an unknown product code is rejected")
    void recommendationIsValidatedAndSaved() throws Exception {
        when(advisor.rank(any(), any(), anyInt())).thenReturn(List.of(
                new Pick("LIFE001", "HIGH", "Long cover for family protection."),
                new Pick("HD-NOT-REAL", "HIGH", "Invented by the model.")));
        // Worked out from today's date, so the test keeps passing after Neha's next birthday.
        int expectedAge = Period.between(NEHA_DATE_OF_BIRTH, LocalDate.now(TestData.ZONE)).getYears();

        mvc.perform(post("/api/recommendations").header("Authorization", tokenFor(NEHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("insuranceGoals", "protect my family",
                                "preferredPolicyType", "LIFE", "preferredTermMonths", 120))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calculatedAge").value(expectedAge))
                .andExpect(jsonPath("$.recommendations", hasSize(1)))
                .andExpect(jsonPath("$.recommendations[0].product.productCode").value("LIFE001"))
                .andExpect(jsonPath("$.recommendations[0].suitability").value("HIGH"))
                .andExpect(jsonPath("$.recommendations[0].reason").value("Long cover for family protection."))
                .andExpect(jsonPath("$.recommendations[0].recommendationItemId").isNumber());

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM policy_recommendations r
                JOIN customers c ON c.customer_id = r.customer_id
                WHERE c.email = ? AND r.customer_goal = ?""", Integer.class, NEHA, "protect my family"))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("AI-09 AI failure returns a retryable 503 and saves nothing")
    void recommendationFailureIsRetryableAndSavesNothing() throws Exception {
        when(advisor.rank(any(), any(), anyInt())).thenThrow(new AdvisorUnavailableException("down"));
        Integer before = jdbc.queryForObject("SELECT COUNT(*) FROM policy_recommendations", Integer.class);

        mvc.perform(post("/api/recommendations").header("Authorization", tokenFor(NEHA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("preferredPolicyType", "HEALTH"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_RECOMMENDATION_UNAVAILABLE"))
                .andExpect(jsonPath("$.recommendations").doesNotExist());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM policy_recommendations", Integer.class))
                .isEqualTo(before);
    }

    @Test
    @DisplayName("AI-10 Recommendation request needs at least one preference")
    void recommendationNeedsAtLeastOnePreference() throws Exception {
        mvc.perform(post("/api/recommendations").header("Authorization", tokenFor(NEHA))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
