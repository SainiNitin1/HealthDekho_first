# HealthDekho IMS – handover notes

Status on 26-Nov-2026. Read this before submitting the deck or running the project on another machine.

Related files:

- Submission deck: `docs/HealthDekho_Capstone_Submission.pptx`
- Full run guide with troubleshooting: `docs/RUN_GUIDE.md`
- Traceability, tests and coverage: `docs/traceability.md`
- Project overview, demo logins and AWS runbook: `README.md`

## 1. What is done

- FR-1, FR-2 and FR-3 are built; the Docker build passes all 40 automated tests (86.2 % line, 65.3 % branch coverage).
- The screens were checked locally with the AI provider switched off.
- AWS deployment exists as templates only (`infra/`). Nothing has been created in AWS.
- The deck is filled with real screenshots from the local app and the Docker build; nothing is mocked up.

The deck has **not** been opened in PowerPoint. It passes package and XML checks, so open it once and look through every slide before submitting.

## 2. What is still open in the deck

| Slide | What is missing | What to do |
|---|---|---|
| 2, 18, 20 | Team name, members, repository link, reviewer and owner names are bracketed placeholders | Type them in |
| 7 | No ranked AI output, because no real Amazon Bedrock call has been made | Switch Bedrock on (run guide, section 5), request recommendations, replace the "unavailable" screenshot |
| 14 (right), 15 | AWS deployment proof still says "PASTE SCREENSHOT", with a note on what to capture | Deploy (run guide, section 7), then capture stack outputs, the application URL and the health check |
| 17 | BMAD screenshots are pending; no C4 views, ADRs, backlog or CI/CD exist | Create the artifacts, or state on the slide that they are not available |
| 9, 10 | Marked "OUT OF SCOPE" (payments and search) instead of deleted, because the template says to keep its structure | Nothing, unless the reviewer wants them removed |
| 19 | Checklist: the first box covers five items and is unticked because one of them is AI audit records; the AI, BMAD and AWS boxes are also unticked | Tick each box once its evidence is in the deck |

## 3. Local database note

Capturing the screenshots registered one policy (HDP-2026-0003) for the Rohan demo account in the local database. To return to the seeded sample data:

```bash
docker compose down -v
```

## 4. How to run it on another machine

Needs only Docker (Docker Desktop or Rancher Desktop). Ports 8080 and 5432 must be free, and the first build needs internet access to Docker Hub, Maven Central and npm.

1. Copy the `healthdekho-ims` folder to the machine and open a terminal inside it.
2. Build and start. The first build takes roughly 5–10 minutes and runs the 40 tests:

   ```bash
   docker compose up --build -d
   ```

3. Wait until this prints a status of `UP`:

   ```bash
   curl http://localhost:8080/actuator/health
   ```

4. Open http://localhost:8080 and sign in with one of the accounts under "Demo logins" in `README.md`.
5. Stop it, keeping the data:

   ```bash
   docker compose stop
   ```

6. Or remove everything, including the database:

   ```bash
   docker compose down -v
   ```

"Get AI Recommendations" answers "unavailable" by default. That is expected: the local setup runs with the AI switched off.

## 5. Not yet run by anyone

- **Real Bedrock call** – `docs/RUN_GUIDE.md`, section 5. Needs an AWS account with the model enabled and credentials that may invoke it.
- **AWS deployment** – `docs/RUN_GUIDE.md`, section 7. Creates billable resources (load balancer, ECS Fargate task, RDS database); `infra/destroy.sh` removes them.

Treat the first run of either as a test.
