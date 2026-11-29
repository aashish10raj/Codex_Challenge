# Ship BankGuard

BankGuard is a synthetic Example Bank demo. Give reviewers the public frontend URL and share the demo analyst credentials privately. The protected playground remains available with demo bypass disabled. Enable bypass only for the intended synthetic comparison.

## Run the release locally

1. Copy `.env.example` to the ignored `.env`. Set independent values for both database passwords, both human passwords, the JWT key and the service API key. Generate the JWT key with `openssl rand -base64 32` and the service key with `openssl rand -hex 32`.
2. Start the three services with `docker compose up -d --build --wait`. Only nginx is published, on loopback port 8080 by default. Set `BANKGUARD_WEB_PORT` to change it. PostgreSQL persists its audit history in a named volume.
3. Export the local environment and run the seed and smoke scripts. Seed checks both demo roles and the bundled YAML policy, then creates synthetic audit records through the protected API. Each invocation adds new samples.

   ```sh
   set -a
   . ./.env
   set +a
   scripts/seed-demo.sh http://127.0.0.1:8080
   scripts/smoke-test.sh http://127.0.0.1:8080
   ```

Use `docker compose down` to stop the stack and retain the audit volume. The database init script runs only when the volume is first created. Rotate database passwords in PostgreSQL before changing existing credentials in the application configuration.

## Deploy on Render and Neon

Render Free web services can sleep, share a workspace usage budget and have cold starts. Check the account limits before creating both web services. [Render free tier](https://render.com/docs/free)

1. **Create the database.** Create a Neon Free project with PostgreSQL 16. Use the direct connection host and the database owner provided by Neon. From a trusted terminal, export the owner connection fields and a fresh runtime role password. Allow `psql` to prompt for the owner password instead of putting it in a connection URL or command history.

   ```sh
   export PGHOST=your-direct-neon-host PGPORT=5432 PGSSLMODE=verify-full PGSSLROOTCERT=system
   export POSTGRES_DB=your-neon-database POSTGRES_USER=your-neon-owner
   # Set BANKGUARD_DB_PASSWORD securely in the environment before running this.
   sh backend/dev/init-runtime.sh
   ```

   SQL-created `bankguard_runtime` starts without elevated Neon roles. Flyway uses the owner to create and grant access to the audit objects. The application pool connects as `bankguard_runtime`. Use a current psql that supports `sslrootcert=system` or provide its trusted CA bundle path. [Neon connection guidance](https://neon.com/docs/connect/connect-from-any-app) · [Neon role guidance](https://neon.com/docs/manage/database-access)

2. **Deploy the backend.** In Render, create a Free **Web Service** from the public repository revision containing these files. Choose Docker, set Root Directory to `backend`, Dockerfile Path to `./Dockerfile`, and Health Check Path to `/health`. Set the following under Environment. Render supplies `PORT`. Keep its generated backend HTTPS URL for the next step. [Render Docker deployment](https://render.com/docs/docker) · [Render health checks](https://render.com/docs/health-checks)

   | Variable | Value |
   | --- | --- |
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `BANKGUARD_DB_URL` | `jdbc:postgresql://<direct-neon-host>:5432/<db>?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
   | `POSTGRES_USER`, `POSTGRES_PASSWORD` | Neon database owner credentials for Flyway |
   | `BANKGUARD_DB_PASSWORD` | Password assigned to `bankguard_runtime` |
   | `BANKGUARD_JWT_SECRET`, `BANKGUARD_API_KEY` | Independent generated secrets |
   | `BANKGUARD_ADMIN_USERNAME`, `BANKGUARD_ADMIN_PASSWORD` | Admin demo account |
   | `BANKGUARD_ANALYST_USERNAME`, `BANKGUARD_ANALYST_PASSWORD` | Distinct analyst demo account |
   | `BANKGUARD_DEMO_BYPASS_ENABLED` | `false`, or `true` to show the synthetic unprotected comparison |
   | `BANKGUARD_TRUSTED_PROXY_PATTERN` | Optional Tomcat regex for the actual proxy source addresses. Prefer the narrowest known provider range. |

3. **Deploy the frontend.** Create a second Free Docker **Web Service** with Root Directory `frontend`, Dockerfile Path `./Dockerfile`, and Health Check Path `/health`. Set `BACKEND_UPSTREAM` to the backend HTTPS origin with no trailing slash. Render supplies the frontend `PORT`. nginx terminates the same-origin routing for `/api/` and verifies the backend server certificate on the upstream link. [Render web services](https://render.com/docs/web-services)

4. **Verify and publish the frontend URL.** Export the same admin and analyst credentials in your terminal and point both scripts at the frontend HTTPS origin. Check the public browser flow once, including the Analyst Console and Dashboard. If a service has slept, try again after the cold start.

   ```sh
   scripts/seed-demo.sh https://YOUR-FRONTEND.onrender.com
   scripts/smoke-test.sh https://YOUR-FRONTEND.onrender.com
   ```

## HTTPS, CORS and runtime controls

- Render terminates public TLS and redirects public HTTP. The backend `prod` profile also rejects application requests unless Tomcat identifies HTTPS through the network-restricted proxy. The default proxy pattern accepts IPv4 private ranges. Use the actual trusted proxy range where known and keep the container listener private to the provider proxy. The bare `GET /health` route also accepts internal HTTP probes and returns only readiness.
- Keep `VITE_API_URL=/api`. The browser talks to the frontend origin, so no cross-origin allowlist or CORS credentials are needed. Keep wildcard CORS disabled. The frontend and backend account secrets never enter the frontend build. nginx forwards the browser's explicit bearer header to the backend.
- The production profile disables Actuator HTTP exposure. `/health` checks the active policy and runtime database connection. The JRE uses a 224 MiB heap cap, 128 MiB metaspace cap, and 32 MiB reserved code cache. The production connection pool is capped at four. Check memory after cold start and test the deployment on the selected free service size.
- Leave database state in Neon. On a failed deploy, restore the preceding compatible image revision through the provider dashboard. Preserve applied Flyway migrations and the audit chain.

## Verification record

On 29 November 2026, a clean local Compose run reached healthy on all three services. The seed script verified both human roles, the active policy, and the synthetic audit entries. Smoke verified `UP`, `ALLOW` and `POLICY_BLOCKED` through nginx. A separate production-profile container rejected a spoofed HTTPS header from an untrusted peer, returned HSTS through the simulated trusted proxy, and returned 404 for Actuator health. Public Render and Neon deployment is pending provider access.
