# PayFlow Wallet Service - Render edition

Java 17 / Spring Boot 3.2 demo API: JWT login, PostgreSQL + JPA, Redis balance caching, top-ups, transfers, history, Swagger and Docker. No frontend is included. Swagger is the browser UI for testing.

**Demo only.** Top-ups create fake funds; there is no payment gateway. Do not use real money, personal data, or a password you use elsewhere. This is learning code, not a production banking service. MySQL has been replaced with PostgreSQL; update your resume stack accordingly after deploying and testing it.

## Run locally with Docker Compose

Requirements: Docker Engine/Desktop with Compose v2, about 1 GB free memory for the stack, and port 8080 available.

```bash
cd payflow-wallet
# Generate a fresh JWT key. Never commit .env.
printf 'JWT_SECRET=%s\n' "$(openssl rand -hex 32)" > .env
docker compose up --build
```

Open http://localhost:8080/swagger-ui/index.html and http://localhost:8080/actuator/health.
The database uses a named volume. `docker compose down` preserves it; `docker compose down -v` deletes all demo data. Compose credentials are local examples; DB/cache ports are not exposed to the host.

## Push to GitHub

Create an empty repository in your own GitHub account. In the extracted payflow-wallet folder, initialize Git, add the files and commit. Then follow the new repository page's instructions to connect your local folder and push the main branch. GitHub Desktop is an alternative: add this folder and publish it to your account.

The repository root must contain render.yaml, pom.xml and Dockerfile, not an extra enclosing folder. Never commit .env or credentials. Use the actual repository URL in your resume.

## Deploy on Render

No account or live deployment has been created for you.

1. Create/sign in to your account at https://render.com and connect the GitHub repository. Render may ask for card verification. Do not choose a paid resource to bypass a prompt.
2. In the dashboard choose New > Blueprint, select the repository and use its root render.yaml.
3. Review the resource summary BEFORE confirming: payflow-wallet web service, payflow-db PostgreSQL, and payflow-cache Key Value must each show Free, all in Singapore. If free capacity is unavailable there, change all three to the same available region and push again. Stop if any price is shown; this project does not authorize paid resources.
4. Apply the blueprint. It wires DB host/port/name/user/password and Redis internal host/port, and generates a unique JWT_SECRET. No secrets need to go into GitHub. Render sets PORT automatically; the app listens on it. Docker builds run the tests.
5. Wait for Live status, then open the HTTPS service URL shown by Render. Append /actuator/health for health and /swagger-ui/index.html for testing. Register two dummy users, authorize with a returned JWT using Swagger's Authorize button, top up and transfer.
6. Add the real live URL and GitHub URL to your project description only after this works.

If Blueprint creation is unavailable, create the three Free resources manually in the same region. For the Docker web service set SPRING_PROFILES_ACTIVE=render, DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD from PostgreSQL's internal connection details; REDIS_HOST and REDIS_PORT from Key Value's internal details; and a fresh random 32+ character JWT_SECRET. Health check: /actuator/health. Keep datastore external IP allowlists empty. Do not paste a postgresql:// connection string into DB_URL: JDBC needs jdbc:postgresql:// and credentials are separate here.

### Free-tier limits (checked 22 October 2026)

- Web: 512 MB / 0.1 CPU, 750 shared free instance hours/workspace/month. Sleeps after 15 idle minutes; the next request can take about a minute.
- **Free PostgreSQL expires after 30 days.** No backups. Do not store anything you cannot lose. Recreating it means empty data and new credentials.
- One Free PostgreSQL and one Free Key Value per workspace. Existing free resources can block this blueprint.
- Free Key Value is in-memory and can lose cache data on restart. PostgreSQL, not Redis, stores authoritative balances.
- Bandwidth/build quotas apply. With a payment method, excess bandwidth can be billed. Check workspace usage and spend settings; a free instance does not guarantee zero account-level charges.
- Free services can restart. The memory settings are a starting point, not a Render capacity guarantee.

Sources: https://render.com/docs/free , https://render.com/pricing , https://render.com/docs/blueprint-spec . Recheck the resource summary before accepting changed terms.

## Configuration

| Variable | Meaning/default |
|---|---|
| PORT | HTTP port, default 8080 |
| JWT_SECRET | Required random 32+ UTF-8 bytes; no built-in shared key |
| JWT_EXPIRATION_MS | Default 86400000 (24h) |
| DB_URL | JDBC URL in default profile; default jdbc:postgresql://localhost:5432/payflow |
| DB_USER, DB_PASSWORD | Credentials; local-only defaults payflow |
| DB_HOST, DB_PORT, DB_NAME | Used instead of DB_URL by render profile |
| REDIS_HOST, REDIS_PORT | Default localhost / 6379; blueprint uses internal endpoints |
| REDIS_USERNAME, REDIS_PASSWORD | Optional for authenticated Redis |
| REDIS_SSL | Default false internally; true for TLS Redis |
| SPRING_PROFILES_ACTIVE | render, local-cache, or render,local-cache |
| JAVA_TOOL_OPTIONS | Docker sets bounded heap/metaspace/code cache and small stacks |

### Without Redis

Opt in: SPRING_PROFILES_ACTIVE=local-cache locally, or render,local-cache on Render. This selects Spring's simple in-memory cache and removes Redis from health checks. This is not automatic failover. Local cache has no TTL and is for a single demo instance only; successful app writes evict affected balances. Do not edit balances directly in SQL. To avoid creating Key Value, remove its service and Redis references from render.yaml before applying, reviewing any deletion separately.

## Curl walkthrough

```bash
BASE=http://localhost:8080   # Replace with your Render HTTPS URL.
curl -s "$BASE/actuator/health"
curl -s -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"name":"Alice","email":"alice@example.com","password":"demo-password-123"}'
curl -s -X POST "$BASE/api/auth/register" -H 'Content-Type: application/json' \
  -d '{"name":"Bob","email":"bob@example.com","password":"demo-password-456"}'
# Copy Alice's token from the first response (local shell only).
TOKEN=YOUR_ALICE_TOKEN
curl -s "$BASE/api/wallet/balance" -H "Authorization: Bearer $TOKEN"
curl -s -X POST "$BASE/api/wallet/topup" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"amount":100,"idempotencyKey":"alice-topup-001"}'
curl -s -X POST "$BASE/api/wallet/transfer" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"toEmail":"bob@example.com","amount":25,"idempotencyKey":"alice-transfer-001"}'
curl -s "$BASE/api/wallet/transactions" -H "Authorization: Bearer $TOKEN"
```

Use a fresh globally unique idempotency key per mutation and the same payload on retries. A sequential retry returns the original transaction. Keys currently share a global namespace, so this is not a multi-tenant financial system. Concurrent same-key requests can get unique-constraint errors and require a retry. Opposite-direction simultaneous transfers can deadlock and need a client retry. Production work needs stronger request-scoped idempotency, ordered locks/retries, two-decimal validation, migrations, limits, reconciliation and a security review.

## Tests and verified scope

With Java 17 and Maven 3.9+: `mvn clean verify`.

18 tests: original 15 JUnit/Mockito tests plus three Spring Boot/H2 deployment smoke tests (health/auth boundary, register + cached balance, Redis response serialization). Test keys are disposable fixtures.

Verified: clean Java 17 Maven build/package and all 18 tests; actual local PostgreSQL 14 + Redis 6 startup and HTTP checks for health, two registrations, repeated cached balance reads, top-up/cache eviction, transfer, sequential same-key retry, final balances 75/25, history, OpenAPI and Swagger HTML. Blueprint validates against Render's official JSON schema.

Not verified: Docker image build and Compose's PostgreSQL 16 / Redis 7 versions; Render account/resource creation, live deploy, cold start or 512 MB stress testing. Test coverage is not a security audit.

Troubleshooting: inspect runtime/build logs, confirm the resources share a region and PostgreSQL has not expired. A 503 health response can mean a DB/cache connection issue. With no Redis use the explicit local-cache profile. Do not expose secrets in logs/screenshots. If the JVM is killed for memory, check usage before changing caps or selecting paid resources.
