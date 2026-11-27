# HealthDekho – Insurance Management System

Capstone scope implemented here (the mandatory requirements):

| Requirement | What it covers |
|---|---|
| FR-1 Customer dashboard, policy discovery and registration | Login, "My Insurance Policies", "Available Insurance Products" (active products the customer has not registered), Register action |
| FR-2 AI insurance recommendation | Spring AI + Amazon Bedrock recommendation of eligible products, validated against the product table and saved to the database |
| FR-3 Insurance policy registration | Pre-filled registration form, server-side validation, policy identifier, premium schedule |
| AWS deployment | One container on ECS Fargate behind a load balancer, RDS PostgreSQL, Secrets Manager, Bedrock |

Payments (FR-4), search (FR-5) and claims (FE-1) are not part of this build.

> **Status:** builds with Docker and all 40 backend tests pass. The screens were checked locally with the AI
> provider switched off. Not yet done: a real Amazon Bedrock call, and the AWS deployment (templates only –
> nothing has been created in AWS).

## Layout

Everything for this project is inside this `healthdekho-ims/` folder. Run every command below from here.

```
backend/            Spring Boot 3.5 (Java 21) – REST API, security, JPA, Flyway, Spring AI
frontend/           React 18 + Vite + Axios single-page app
infra/              CloudFormation template and deploy/destroy scripts
docs/               Traceability, ER diagram and test evidence for the solution deck
Dockerfile          Builds the React app, packages it inside the Spring Boot jar, produces one image
docker-compose.yml  Local run: PostgreSQL + the application
```

Backend packages (`com.healthdekho.ims`): `customer`, `product`, `policy`, `recommendation`
(+ `recommendation.ai` for the model integration), `security`, `config`, `common`, `web`.
Each feature follows Controller → Service → Repository, with entities kept internal and records used as DTOs.

## Run locally

Running this on a machine that has never seen it? Follow the step-by-step guide in
[docs/RUN_GUIDE.md](docs/RUN_GUIDE.md) (prerequisites, start, sign in, reset, troubleshooting).

### Option A – Docker (nothing else to install)

```bash
docker compose up --build
```

Open http://localhost:8080. The AI provider defaults to `none` here, so "Get AI Recommendations" answers
"AI recommendations are unavailable right now" – the rest of the application works normally.
To call the real model, export AWS credentials that can invoke Bedrock and run:

```bash
AI_CHAT_PROVIDER=bedrock-converse docker compose up --build
```

### Option B – run the two parts separately

```bash
docker compose up db
```

```bash
cd backend && AI_CHAT_PROVIDER=none mvn spring-boot:run -Dspring-boot.run.profiles=local
```

```bash
cd frontend && npm install && npm run dev
```

Open http://localhost:5173 (Vite proxies `/api` to the backend on port 8080).

### Tests

```bash
cd backend && mvn verify
```

Without a local Maven setup, `docker compose build app` runs the same tests as part of the image build.

40 tests: premium calculations (`PremiumCalculatorTest`), registration rules (`PolicyRegistrationServiceTest`),
the recommendation service with the model mocked – success, failure, timeout, invalid output
(`RecommendationServiceTest`) – and `ApiIntegrationTest`, which drives the REST API end to end on an in-memory
database. Each test carries a test-case ID (AUTH, DASH, DISC, AI, REG) that is mapped to the user stories in
`docs/traceability.md`. The coverage report is written to `backend/target/site/jacoco`.

## Demo logins

Seeded by `V2__seed_sample_data.sql`. All three use the password `HealthDekho@123`.
These are demo accounts only – change or remove them before any real use.

| Email | Customer | Already holds |
|---|---|---|
| aarav.sharma@example.com | Aarav Sharma (born 15 Apr 1990) | HDP-2026-0001 |
| meera.iyer@example.com | Meera Iyer (born 22 Sep 1985) | HDP-2026-0002 |
| rohan.verma@example.com | Rohan Verma (born 10 Jan 2000) | nothing |

## API summary

All endpoints except login and health require `Authorization: Bearer <token>`. The customer is always taken
from the token, never from the request, so one customer cannot read or register on behalf of another.

| Method and path | Purpose |
|---|---|
| `POST /api/auth/login` | Email + password → access token |
| `GET /api/customers/me` | Signed-in customer's profile |
| `GET /api/policies` | The customer's policies |
| `GET /api/policies/{policyNumber}` | One policy with its premium schedule |
| `GET /api/products/available` | Active products not yet held, with `ageEligible` |
| `GET /api/products/{productCode}/registration-preview?startDate=` | Pre-filled form data, calculated values and any eligibility issues |
| `POST /api/policies` | Register (`productCode`, `startDate`, optional `recommendationItemId`) → 201 |
| `POST /api/recommendations` | Generate and save recommendations; 503 `AI_RECOMMENDATION_UNAVAILABLE` if the model cannot answer |
| `GET /actuator/health` | Health check |

Errors use one shape: `{ "code", "message", "fieldErrors": [{ "field", "message" }] }`.

## Business rules (all calculated on the server)

- Installments = term in months ÷ months per frequency. Total premium = premium × installments.
- Maturity date = start date + term − 1 day.
- Installment *n* is due at start date + (*n* − 1) × frequency; the grace period ends one month after the due date.
- Registration is refused when the product is inactive, the start date is in the past, the customer's age
  on the start date is outside the product's entry-age range, or the customer already holds the product
  (also enforced by a database unique constraint).
- Policy numbers are `HDP-{year}-{sequence}` from a database sequence.
- Policy and schedule are saved in one transaction: either both exist or neither does.

## How the AI recommendation works

1. The service works out the customer's age and builds the candidate list itself:
   active products, minus ones already held, minus ones the customer is not age-eligible for.
2. Only age, goals, preferred term, preferred type and that candidate list are sent to the model –
   no name, email, phone or date of birth.
3. The model returns product codes with a suitability label and a reason. The service keeps only codes
   that are in the candidate list, removes duplicates, caps the list, and normalises the labels.
4. The request, model name, model version, prompt version and each recommended item are saved.
5. If the model is unavailable, times out (`AI_TIMEOUT_SECONDS`, default 25) or returns nothing usable,
   the API answers 503 `AI_RECOMMENDATION_UNAVAILABLE`, nothing is saved and nothing is made up; the screen
   asks the customer to try again.
6. If the customer has no eligible unregistered product, the model is not called and the screen says so.

The model never calculates premiums, dates or eligibility, and registering a recommended product goes through
exactly the same validation as any other registration.

## Configuration

| Variable | Default | Notes |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | localhost, 5432, healthdekho, healthdekho, healthdekho | PostgreSQL connection |
| `JWT_SECRET` | none (required; the `local` profile supplies a throwaway value) | At least 32 characters |
| `JWT_TTL_MINUTES` | 60 | Token lifetime |
| `AI_CHAT_PROVIDER` | `bedrock-converse` | `none` = AI switched off; the recommendation request answers "unavailable" |
| `BEDROCK_MODEL_ID` | `anthropic.claude-opus-5-5` | Model or inference-profile ID – confirm the exact ID in the Bedrock console for your region |
| `AWS_REGION` | `us-east-1` | Bedrock region |
| `AI_TIMEOUT_SECONDS` | 25 | Model call timeout |
| `APP_TIME_ZONE` | `Asia/Kolkata` | "Today" for age and start-date checks |

## Deploy to AWS

What gets created (`infra/healthdekho.yml`): a VPC with two public and two private subnets, an Application
Load Balancer, an ECS Fargate service running the single application image, an RDS PostgreSQL `db.t4g.micro`
in the private subnets, two Secrets Manager secrets (database credentials and JWT key, both generated),
a CloudWatch log group, and IAM roles (the task role may only invoke Bedrock models).
**These resources cost money while they exist.**

Before the first deploy:

1. Sign in with the AWS CLI (`aws sts get-caller-identity` must work) using an identity allowed to create
   the resources above, and have Docker running.
2. In the Amazon Bedrock console for your region, make sure the model is enabled for the account and note its
   exact model or inference-profile ID. If you skip this, everything except AI recommendations still works.

Deploy (builds the image, pushes it to ECR, creates or updates the stack, prints the URL):

```bash
AWS_REGION=us-east-1 infra/deploy.sh
```

Optional settings: `BEDROCK_MODEL_ID=...`, `AI_CHAT_PROVIDER=none`, `STACK_NAME=...`,
`CERTIFICATE_ARN=...` (an ACM certificate – turns on HTTPS and redirects HTTP to it).

Without a certificate the site is served over plain HTTP, which is acceptable for a short demo with the seeded
accounts but not for real customer data.

### Runbook

| Task | How |
|---|---|
| Find the URL | Stack output `ApplicationUrl` |
| Check health | `curl <url>/actuator/health` |
| Read logs | `aws logs tail /ecs/healthdekho --follow --region <region>` |
| Release a new version | Run `infra/deploy.sh` again; ECS rolls forward and rolls back automatically if the new task is unhealthy |
| Recommendations always say "unavailable" | Read the application logs for the model error – usually the model is not enabled or `BEDROCK_MODEL_ID` is wrong for the region |
| Turn the AI off | Redeploy with `AI_CHAT_PROVIDER=none` |
| Rotate the JWT key | Change the JWT secret value in Secrets Manager and force a new ECS deployment (signs everyone out) |
| Remove everything | `AWS_REGION=<region> infra/destroy.sh` – deletes the database and its data |

Database changes are applied by Flyway when the application starts (`backend/src/main/resources/db/migration`).
