# FinPilot AI

FinPilot AI is a personal financial management monorepo. It includes a React application, a Spring Boot REST API, a PostgreSQL database, and a small FastAPI ML-service scaffold.

## Modules

| Module | Status | What is included |
|---|---|---|
| 1. Authentication & user management | Done | Email verification, login, rotating refresh sessions, password reset, profile/settings, session revocation |
| 2. Onboarding & financial profiling | Done | Resumable profile wizard, income/employment/preferences persistence, configurable risk scoring and experience level |
| 3. Financial accounts | Pending | — |
| 4. Transactions | Pending | — |
| 5. Budgets | Pending | — |
| 6. Savings goals | Pending | — |
| 7. Debt management | Pending | — |
| 8. Investments | Pending | — |
| 9. Financial insights | Pending | — |
| 10. AI assistant | Pending | — |
| 11. Notifications | Pending | — |
| 12. Reports | Pending | — |
| 13. Import & export | Pending | — |
| 14. Admin tools | Pending | — |
| 15. Billing | Pending | — |
| 16. Integrations | Pending | — |

## Requirements

- Docker Desktop with the Linux container engine enabled
- Node.js 20+ and npm (or use the frontend Docker image)
- Java 21 and Maven 3.9+ (or use the backend Docker image)
- Python 3.11+ (only needed to run the ML service outside Docker)

## Run the complete stack (recommended)

1. Install and start Docker Desktop. Make sure its Linux container engine is running. In PowerShell, from the repository root, verify Docker can reach the engine:

```powershell
docker info
```

2. Create the local environment file and start the services:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Keep this terminal open to see service logs. The first build can take several minutes. When the services are ready, open:

- Frontend: <http://localhost:5173>
- Backend API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- ML health check: <http://localhost:8000/health>
- PostgreSQL: `localhost:5432`

Check that the API responds at <http://localhost:8080/api/health>. To stop the stack, press `Ctrl+C`. To run it in the background instead, use `docker compose up --build -d`; view logs with `docker compose logs -f`, and stop it with `docker compose down`.

pgAdmin is optional. With the stack running, start its profile in another terminal using `docker compose --profile tools up -d pgadmin`; open <http://localhost:5050> and sign in with `PGADMIN_EMAIL` and `PGADMIN_PASSWORD` from `.env`.

The supplied `.env.example` values are for local development only. Change the JWT secret and passwords before deploying.

### Port already in use

The default ports are 5173 (frontend), 8080 (backend), 5432 (PostgreSQL), and 8000 (ML service). If a local PostgreSQL server already uses 5432, either stop that server before starting Compose or change `POSTGRES_PORT` in `.env` to an unused port such as `5433`. The backend container connects to the Compose database over the internal Docker network, so changing the published host port does not change its database URL.

## Run services without Docker

This option runs the frontend and backend directly on Windows and connects the backend to a PostgreSQL server installed on the machine.

### 1. Configure PostgreSQL

Start the local PostgreSQL service and make sure it listens on port 5432. Open **SQL Shell (psql)** and connect to the `postgres` database as a PostgreSQL administrator (often the `postgres` user). Create a dedicated local development login and database:

```sql
CREATE ROLE finpilot WITH LOGIN PASSWORD 'finpilot';
CREATE DATABASE finpilot OWNER finpilot;
```

If the role already exists, run this instead of the `CREATE ROLE` command:

```sql
ALTER ROLE finpilot WITH LOGIN PASSWORD 'finpilot';
```

If the database already exists, run these instead of the `CREATE DATABASE` command:

```sql
ALTER DATABASE finpilot OWNER TO finpilot;
GRANT ALL PRIVILEGES ON DATABASE finpilot TO finpilot;
\c finpilot
GRANT ALL ON SCHEMA public TO finpilot;
```

The password here matches the development defaults in `application.yml` and `.env.example`. Do not use this password for a production database. If you choose a different username, password, database name, or port, set the corresponding `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and `DATABASE_URL` values in the backend environment.

> SQL Shell may ask for a server, port, database, username, and password when it opens. Use `localhost`, `5432`, `postgres`, and your PostgreSQL administrator credentials. The administrator password is set during PostgreSQL installation; it is not necessarily the same as the FinPilot development password.

### 2. Start the backend

In a PowerShell terminal at the repository root, set the database values for this terminal and start Spring Boot:

```powershell
$env:DATABASE_URL = "jdbc:postgresql://localhost:5432/finpilot"
$env:DATABASE_USERNAME = "finpilot"
$env:DATABASE_PASSWORD = "finpilot"
Set-Location .\backend
mvn spring-boot:run
```

Keep this terminal open. On startup, Flyway creates/updates the schema from `backend/src/main/resources/db/migration`; Hibernate validates it. Confirm the API is ready at <http://localhost:8080/api/health> and Swagger is available at <http://localhost:8080/swagger-ui.html>. Verification and password-reset links are printed in this terminal when SMTP is disabled.

If the `mvn` command is not found, install Maven 3.9+ and add its `bin` directory to `PATH`. Java 21 must also be available on `PATH`.

### 3. Start the frontend

Open a second PowerShell terminal at the repository root:

```powershell
Set-Location .\frontend
npm ci
npm run dev
```

Open <http://localhost:5173>. Vite uses `http://localhost:8080/api` by default. If the API is on a different origin, set `VITE_API_URL` before starting Vite, for example:

```powershell
$env:VITE_API_URL = "http://localhost:8080/api"
npm run dev
```

Stop either service with `Ctrl+C` in its terminal.

### 4. Optionally run the ML scaffold

With Python 3.11+ installed, in another terminal:

```powershell
Set-Location .\ml-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
python -m app.main
```

The health endpoint is <http://localhost:8000/health>.

### PostgreSQL connection troubleshooting

- `password authentication failed for user "finpilot"` means the backend reached a PostgreSQL server, but the username/password do not match that server. Check `DATABASE_USERNAME` and `DATABASE_PASSWORD`, then update the local role password as described above.
- `Connection refused` usually means PostgreSQL is stopped, listening on another port, or blocked by local networking configuration.
- If Docker Compose reports that port 5432 is already allocated, a local PostgreSQL service is probably using it. Stop that service or set `POSTGRES_PORT=5433` in `.env` before starting Compose.
- Do not run the local backend against `localhost:5432` unless that database has the `finpilot` role and database configured. Compose creates its own database with the values in `.env`; it does not configure a separately installed PostgreSQL server.

## Register and try the application

There is no pre-seeded production or demo account. Once the backend and frontend are running:

1. Open <http://localhost:5173> and choose **Create an account**.
2. Register with a valid email address and a password that meets the form requirements.
3. With the default local email implementation, find the verification URL in the backend terminal and open it in the browser.
4. Sign in. A new account is sent to the onboarding wizard; complete the steps and submit to see the risk profile.
5. Use the account page to update settings, change the password, and review/revoke active sessions.

For API-based testing, see the Swagger UI at <http://localhost:8080/swagger-ui.html>. SMTP can be configured with the `SMTP_*` variables if verification and reset emails should be delivered rather than logged.

## Environment variables

Copy `.env.example` to `.env`. Docker Compose reads it automatically. For separate local processes, export the variables in the process environment or use equivalent IDE run configurations.

| Variable(s) | Purpose |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` | PostgreSQL container database, account, password, and host port |
| `PGADMIN_EMAIL`, `PGADMIN_PASSWORD`, `PGADMIN_PORT` | Optional pgAdmin login and host port |
| `SERVER_PORT`, `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | Spring API port and JDBC connection |
| `FRONTEND_URL` | Exact browser origin allowed by backend CORS |
| `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS` | Signing secret and access/refresh token lifetimes in milliseconds |
| `EMAIL_FROM`, `SMTP_ENABLED`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | Email sender. SMTP is opt-in; disabled mode prints verification/reset links in the backend console for local development. |
| `VITE_API_URL`, `FRONTEND_PORT` | Browser-visible API base URL and Compose frontend host port |
| `ML_PORT` | ML-service host port |
| `RISK_WEIGHT_COMFORT`, `RISK_WEIGHT_HORIZON`, `RISK_WEIGHT_BEHAVIOR` | Non-negative scoring weights; must sum to 1 |
| `RISK_CONSERVATIVE_MAX`, `RISK_MODERATE_MAX` | Inclusive score boundaries for risk classifications |
| `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_MODEL` | Optional OpenAI-compatible chat-completions provider; no key is required for the rest of the app |

## API and tests

- API docs: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Backend tests: `mvn test` from `backend` (unit tests plus H2-backed authentication endpoint integration tests; PostgreSQL is not required for tests)
- Frontend production build: `npm run build` from `frontend`

The onboarding score is calculated from risk comfort, investment horizon, and stated behavior. Its weights and category boundaries are environment-configurable. The risk result includes a weighted score breakdown and financial-experience classification.

## Deployment notes

- Deploy `frontend` to Vercel and set `VITE_API_URL` to the public API origin plus `/api`.
- Deploy the backend Dockerfile to Render/Railway with PostgreSQL, a private `DATABASE_URL`, a strong `JWT_SECRET`, and `FRONTEND_URL` set to the deployed frontend origin.
- Deploy `ml-service` with its Dockerfile when needed; currently it exposes only a health endpoint.
- SMTP is optional locally; configure provider credentials and `SMTP_ENABLED=true` for a deployed environment.


## Income & Expenses (feature branch)

The `feature/income-expense-management` branch adds an authenticated finance workspace backed by PostgreSQL and Spring Boot.

### Currency and data model
- Transaction amounts are stored as `NUMERIC(19,2)` and returned in INR (₹); floating-point arithmetic is not used for server-side money calculations.
- A transaction belongs to the authenticated user and has an `INCOME` or `EXPENSE` type, category, amount, description, date, optional payment method/merchant/notes, and recurring flag.
- System categories are shared and read-only; custom categories belong to their creating user.
- Existing V1 identity/onboarding migration is unchanged. V2 adds finance tables and changes profile/preference currency defaults to INR.

### API (JWT required)
- `GET /api/finance/categories?type=INCOME|EXPENSE` — list system and personal categories.
- `POST /api/finance/categories` — create a personal category. Body: `{ "name": "Freelance", "type": "INCOME", "color": "#63866A" }`.
- `GET /api/finance/transactions?from=YYYY-MM-DD&to=YYYY-MM-DD&type=INCOME|EXPENSE` — list the authenticated user's transactions in the date range (defaults to current month).
- `POST /api/finance/transactions` — create a transaction.
- `PUT /api/finance/transactions/{id}` — update an owned transaction.
- `DELETE /api/finance/transactions/{id}` — delete an owned transaction.
- `GET /api/finance/dashboard?month=YYYY-MM` — monthly income, expenses, net cash flow, savings rate, category totals and daily totals.

Transaction request example:
```json
{
  "categoryId": "category-uuid",
  "type": "EXPENSE",
  "amount": 425.50,
  "description": "Groceries",
  "transactionDate": "2026-12-29",
  "paymentMethod": "UPI",
  "merchant": "Local supermarket",
  "notes": "",
  "recurring": false
}
```

### Frontend
After sign-in and onboarding, open **Income & expenses** from the sidebar or visit `/finance`. Choose a month, record income/expenses, create custom categories, review the transaction list and view three pie charts: expense mix, income mix, and income utilization (including an explicit overspending state).

### Run locally
Use the existing Docker Compose workflow. Flyway applies V2 automatically when the backend starts against the configured PostgreSQL database. For a frontend-only run use `npm install` and `npm run dev` in `frontend`; for backend use Java 21 and `mvn spring-boot:run` in `backend`.


## Finance workspace additions

The authenticated finance workspace is available at `/finance` and `/planning`.

### Transactions and dashboard

- `GET /api/transactions/categories?type=EXPENSE|INCOME` — list shared and user-owned categories.
- `POST /api/transactions/categories` — create a custom category.
- `GET /api/transactions?from=YYYY-MM-DD&to=YYYY-MM-DD&type=EXPENSE&categoryId=<uuid>` — list the signed-in user's transactions with optional filters.
- `POST /api/transactions`, `PUT /api/transactions/{id}`, `DELETE /api/transactions/{id}` — create, edit and delete transactions.
- `GET /api/transactions/summary?month=YYYY-MM` — monthly totals, category breakdowns and six-month cash-flow trend.

### Accounts, budgets and insights

- `GET /api/finance/accounts`, `POST /api/finance/accounts`, `PUT /api/finance/accounts/{id}`, `DELETE /api/finance/accounts/{id}` — manage account labels and opening balances. Deletion archives an account.
- `GET /api/finance/budgets?month=YYYY-MM`, `PUT /api/finance/budgets`, `DELETE /api/finance/budgets/{id}` — manage monthly expense-category limits.
- `GET /api/finance/insights?month=YYYY-MM` — aggregate cash-flow and budget insights. When an OpenAI-compatible provider is configured, the service adds a generated narrative; otherwise it returns a deterministic educational summary.

All finance endpoints require a valid authenticated user session. Queries are scoped to the authenticated user's records. Monetary values are stored and displayed in INR. Configure `LLM_BASE_URL`, `LLM_API_KEY` and `LLM_MODEL` to enable generated AI commentary; never commit API keys to the repository.
