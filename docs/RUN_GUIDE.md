# HealthDekho IMS – how to run it on another machine

This guide assumes you received the `healthdekho-ims/` folder (zip or copy) and have never run it before.
Nothing from the original author's machine is needed.

## 1. What you need

| Need | Why | Check |
|---|---|---|
| Docker with Compose v2 – Docker Desktop, Rancher Desktop (dockerd/moby engine) or Docker Engine on Linux | Builds and runs everything; Java, Maven and Node are **not** needed on your machine | `docker compose version` prints a version |
| Internet access during the first build | Pulls base images (Docker Hub) and libraries (Maven Central, npm registry) | – |
| Ports 8080 and 5432 free | 8080 = application, 5432 = PostgreSQL | see Troubleshooting |
| About 4 GB of memory available to Docker and 3 GB of disk | Maven build and tests run inside Docker | – |

## 2. Start it

1. Start Docker (Docker Desktop or Rancher Desktop) and wait until it reports it is running.
2. Open a terminal **in the `healthdekho-ims` folder** (the one that contains `docker-compose.yml`).
3. Build and start:

   ```bash
   docker compose up --build -d
   ```

   The first build takes roughly 5–10 minutes: it builds the React UI, compiles the backend and runs the
   40 automated tests. If a test fails the build stops. Later starts take seconds.

4. Wait for the application to be ready (repeat until it prints `{"status":"UP"...}`):

   ```bash
   curl http://localhost:8080/actuator/health
   ```

5. Open http://localhost:8080 in a browser.

The database schema and sample data are created automatically on first start (Flyway migrations).

## 3. Sign in and try it

Use one of the demo accounts listed under **Demo logins** in `README.md` (same password for all three, shown there).

| Sign in as | What you should see |
|---|---|
| aarav.sharma@example.com | One policy (HDP-2026-0001) in "My Insurance Policies" and the two products he does not hold in "Available Insurance Products" |
| rohan.verma@example.com | "No registered insurance policies found" and all three products |

Things to try:

1. **Register a policy** – click *Register* on a product, keep today's date as the start date, submit.
   You get a policy number (`HDP-<year>-<sequence>`), maturity date, total premium and the premium schedule.
   The product then disappears from "Available Insurance Products".
2. **Validation** – choose a start date in the past: "The policy start date cannot be in the past."
3. **AI recommendation** – fill the panel and click *Get AI Recommendations*. With the default local setup the
   AI is switched off, so the expected answer is "AI recommendations are unavailable right now. Please try
   again in a moment." This is not a fault. See section 5 to switch the real model on.

## 4. Stop, restart, reset

Stop (keeps the data):

```bash
docker compose stop
```

Start again:

```bash
docker compose up -d
```

Remove everything including the database (next start is back to the sample data):

```bash
docker compose down -v
```

See the application log:

```bash
docker compose logs -f app
```

## 5. Optional – real AI recommendations (Amazon Bedrock)

Needs an AWS account where the chosen model is enabled in Amazon Bedrock, and credentials allowed to call
`bedrock:InvokeModel`. This has **not** been run by the author yet, so treat the first run as a test.

1. In the Amazon Bedrock console, in your region, confirm the model is enabled and copy its exact model ID or
   inference-profile ID.
2. In the same terminal, export temporary AWS credentials (`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` and,
   if you have one, `AWS_SESSION_TOKEN`). Never write them into a file in this folder.
3. Start with the AI switched on (replace the two values):

   ```bash
   AI_CHAT_PROVIDER=bedrock-converse AWS_REGION=us-east-1 BEDROCK_MODEL_ID=<model-id> docker compose up -d
   ```

If the screen still says "unavailable", run `docker compose logs app` – the model error is logged there
(usually the model is not enabled, or the ID is wrong for the region).

## 6. Optional – run the tests only

```bash
docker compose build app
```

The build output ends with the Maven test summary (`Tests run: 40, Failures: 0, Errors: 0, Skipped: 0`).
To build without running the tests: `docker compose build --build-arg SKIP_TESTS=true app`.

With Java 21 and Maven installed you can instead run `cd backend && mvn verify`; the coverage report is then
in `backend/target/site/jacoco/index.html`.

## 7. Optional – deploy to AWS

This creates billable resources (load balancer, ECS Fargate task, RDS database). It has **not** been run by
the author; only the templates exist.

You need: the AWS CLI v2 signed in (`aws sts get-caller-identity` works) with permission to create VPC, ECS,
RDS, ECR, IAM, Secrets Manager and CloudFormation resources, plus Docker running.

Deploy (builds the image, pushes it to ECR, creates the stack, prints the URL):

```bash
AWS_REGION=us-east-1 infra/deploy.sh
```

Then open the printed `ApplicationUrl` and check `<url>/actuator/health`.

Remove everything again (deletes the database and its data):

```bash
AWS_REGION=us-east-1 infra/destroy.sh
```

More options and the runbook are in `README.md` under "Deploy to AWS".

## 8. Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `Cannot connect to the Docker daemon` | Docker is not running. Start Docker Desktop / Rancher Desktop and retry. With Rancher Desktop, choose the **dockerd (moby)** container engine in its settings. |
| `port is already allocated` for 5432 | Another PostgreSQL is running. In `docker-compose.yml` change `"5432:5432"` to `"5433:5432"` and start again (the application is not affected). |
| `port is already allocated` for 8080 | Something else uses 8080. In `docker-compose.yml` change `"8080:8080"` to `"8081:8080"` and open http://localhost:8081. |
| Build fails while downloading dependencies | No route to Docker Hub, Maven Central or the npm registry (proxy or VPN). Retry on a network that allows them. |
| Build fails with a test failure | The log names the failing test. Do not skip tests to hide it unless you only need to look at the screens. |
| Browser shows nothing right after start | The application needs 20–40 seconds after the containers start. Check the health URL in step 4. |
| "Invalid email or password." | Use the exact email and password from "Demo logins" in `README.md`. |
| Signed out after an hour | Normal – the sign-in token lasts 60 minutes. Sign in again. |
| "AI recommendations are unavailable right now" | Expected unless you followed section 5. |
| Want a clean database | `docker compose down -v`, then start again. |
