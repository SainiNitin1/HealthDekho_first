# HealthDekho IMS – traceability and evidence for the solution deck

Scope: FR-1, FR-2, FR-3 and AWS deployment. US-06 (pay premiums), US-07 (search) and FE-1 (claims) are out of scope.

## 1. Requirement traceability

| ID | Story | Constraint | Where it is implemented | Test cases | Status |
|---|---|---|---|---|---|
| US-01 | Authenticate | Security + isolation | Login screen; `POST /api/auth/login`; Spring Security with JWT; customer always taken from the token | AUTH-01, AUTH-02, AUTH-03 | Automated tests pass |
| US-02 | Dashboard | Customer policies only | "My Insurance Policies" table; `GET /api/policies`; empty text "No registered insurance policies found" | DASH-01, DASH-02 | Automated tests pass; screen checked locally |
| US-03 | Discover products | Active + no duplicates | "Available Insurance Products" table with Register action; `GET /api/products/available` | DISC-01 | Automated tests pass; screen checked locally |
| US-04 | AI recommendations | Explainable + safe failure | "AI Insurance Recommendation" panel; `POST /api/recommendations`; Spring AI + Amazon Bedrock; `ai_recommendation_request` / `ai_recommendation_item` | AI-01 … AI-10 | Automated tests pass with the model mocked; **no real Bedrock call made yet** |
| US-05 | Register policy | Eligibility, calculations, duplicate rule | "Insurance Policy Registration" form; registration preview and `POST /api/policies`; policy + installments in one transaction | REG-01 … REG-21 | Automated tests pass; form checked locally |
| US-06 | Pay premiums | – | Not built (out of scope) | PAY-* | – |
| US-07 | Search policies | – | Not built (out of scope) | SEA-* | – |

## 2. Test cases

All 40 are automated (JUnit 5, Mockito, MockMvc on in-memory H2) and run during `docker compose build app`.
Result of the last run: **40 run, 0 failed, 0 skipped**.

| ID | What is checked | Test class |
|---|---|---|
| AUTH-01 | API calls without a token are denied | ApiIntegrationTest |
| AUTH-02 | Invalid credentials return 401 with a generic error | ApiIntegrationTest |
| AUTH-03 / DASH-02 | Another customer's policy is not accessible | ApiIntegrationTest |
| DASH-01 / DISC-01 | Dashboard shows own policies and only active, unregistered products | ApiIntegrationTest |
| AI-01 | Recommendations are saved with reason, suitability and model metadata | RecommendationServiceTest |
| AI-02 | Only active, unregistered, age-eligible database products are sent to Spring AI | RecommendationServiceTest |
| AI-03 | Product codes the model returns are validated; unknown ones are rejected | RecommendationServiceTest |
| AI-04 | AI failure: no recommendation is shown or saved, the customer may retry | RecommendationServiceTest |
| AI-05 | Only unknown product codes returned: nothing is recommended or saved | RecommendationServiceTest |
| AI-06 | AI timeout: no fabricated recommendation is displayed | RecommendationServiceTest |
| AI-07 | No eligible products: the model is not called | RecommendationServiceTest |
| AI-08 | Recommendation through the API is saved; an unknown product code is rejected | ApiIntegrationTest |
| AI-09 | AI failure returns a retryable 503 and saves nothing | ApiIntegrationTest |
| AI-10 | Recommendation request needs at least one preference | ApiIntegrationTest |
| REG-01 | Total premium payable = premium × number of installments | PremiumCalculatorTest |
| REG-02 | Total premium is BigDecimal with two decimal places | PremiumCalculatorTest |
| REG-03 | Maturity date = start date + term − 1 day | PremiumCalculatorTest |
| REG-04 | Installment schedule matches the brief sample | PremiumCalculatorTest |
| REG-05 | Installment schedule sums to the total premium | PremiumCalculatorTest |
| REG-06 | Month-end start date does not drift | PremiumCalculatorTest |
| REG-07 | Term must be a whole number of premium periods | PremiumCalculatorTest |
| REG-08 | Premium amount must be positive | PremiumCalculatorTest |
| REG-09 | Registration saves the policy with calculated values and full schedule | PolicyRegistrationServiceTest |
| REG-10 | Start date in the past is rejected | PolicyRegistrationServiceTest |
| REG-11 | Inactive product cannot be registered | PolicyRegistrationServiceTest |
| REG-12 | Customer outside min/max entry age is rejected | PolicyRegistrationServiceTest |
| REG-13 | Entry age is measured on the policy start date | PolicyRegistrationServiceTest |
| REG-14 | Duplicate registration is rejected with 409 | PolicyRegistrationServiceTest |
| REG-15 | Concurrent duplicate caught by the database is reported as 409 | PolicyRegistrationServiceTest |
| REG-16 | Product with inconsistent term and frequency is rejected | PolicyRegistrationServiceTest |
| REG-17 | Unknown product code is not found | PolicyRegistrationServiceTest |
| REG-18 | Registration form is pre-populated with calculated fields, nothing saved | PolicyRegistrationServiceTest |
| REG-19 | Registration form lists every failed validation | PolicyRegistrationServiceTest |
| REG-20 | Register a policy end to end, then the duplicate returns 409 | ApiIntegrationTest |
| REG-21 | Past start date and missing mandatory fields are rejected | ApiIntegrationTest |

## 3. Code coverage (JaCoCo, last build)

Overall: **86.2 % lines, 65.3 % branches**.

| Area | Lines | Branches |
|---|---|---|
| `RecommendationService` | 94 % | 80 % |
| `PolicyRegistrationService` | 90 % | 71 % |
| `PremiumCalculator` | 96 % | 92 % |
| `ProductService` | 100 % | 100 % |
| `AuthService` | 100 % | 75 % |
| package `recommendation` | 92.6 % | 77.5 % |
| package `policy` | 93.3 % | 76.1 % |
| package `security` | 95.4 % | 75.0 % |
| package `product` | 100 % | 83.3 % |
| package `common` | 51.0 % | 16.7 % |
| package `recommendation.ai` (the real Bedrock call) | 21.1 % | 0 % |

The low figure for `recommendation.ai` is because tests mock the model; the real call is not exercised.

## 4. Database – seven tables

```mermaid
erDiagram
    customer ||--o{ customer_policy : holds
    insurance_product ||--o{ customer_policy : "registered as"
    customer_policy ||--|{ premium_installment : "scheduled into"
    premium_installment ||--o{ premium_payment : "paid by"
    customer ||--o{ ai_recommendation_request : asks
    ai_recommendation_request ||--|{ ai_recommendation_item : contains
    insurance_product ||--o{ ai_recommendation_item : "recommended in"
```

| Table | Primary key | Unique constraints | Foreign keys |
|---|---|---|---|
| `customer` | `customer_id` | `email` | – |
| `insurance_product` | `product_id` | `product_code` | – |
| `customer_policy` | `policy_id` | `policy_number`; (`customer_id`, `product_id`) | `customer`, `insurance_product` |
| `premium_installment` | `installment_id` | (`policy_id`, `installment_number`) | `customer_policy` |
| `premium_payment` | `payment_id` | `transaction_reference` | `premium_installment` |
| `ai_recommendation_request` | `recommendation_request_id` | – | `customer` |
| `ai_recommendation_item` | `recommendation_item_id` | (`recommendation_request_id`, `product_id`) | `ai_recommendation_request`, `insurance_product` |

`premium_payment` exists in the schema but is not used, because payments (FR-4) are out of scope.
Schema: `backend/src/main/resources/db/migration/V1__create_schema.sql`.

## 5. Evidence still pending in the submission deck

The solution deck includes the schema summary, visual ER diagram, planned AWS topology, deployment flow, and requirement traceability. These items still need live or project-specific evidence before final submission:

- (Done in `docs/HealthDekho_Capstone_Submission.pptx`: local screenshots of login, dashboard, recommendation and registration, test results, coverage, ER diagram and schema.)
- A screenshot of AI recommendations from a real Amazon Bedrock call – this has not been run yet.
- AWS evidence (stack outputs, application URL, health check) – nothing has been deployed; only the templates in `infra/` exist.
- Project and team details, plus any BMAD artifacts required by the submission template.
