# FinFlow Project Context & Developer Reference

This document serves as a complete reference for any AI agent or engineer onboarding to the **FinFlow** repository. It details the system architecture, design decisions, database schemas, messaging topologies, API contracts, and the current development status.

---

## 1. Project Definition & Philosophy
**FinFlow** is an internal Merchant Payment Platform that manages the complete lifecycle of payments for merchant applications. It prioritizes strict transaction safety, accounting double-entry correctness, idempotency, auditability, and durability.

### Core Architecture Boundaries
1.  **Shared-Nothing Databases**: FinFlow does not share a database with merchant applications (e.g. *AutoPrint*). All integration is strictly REST API and async Webhooks.
2.  **Wallet Ownership**: Merchant applications own customer accounts; FinFlow owns the stored-value customer wallets, platform cash registers, and double-entry ledger journals.
3.  **Strict Lock Sequencing**: To eliminate database deadlocks under concurrent settlements, locks are always acquired in a fixed priority sequence:
    `PlatformAccount` (Priority 1) → `Wallet` (Priority 2) → `Merchant` (Priority 3)

---

## 2. Technology Stack
*   **Backend**: Spring Boot 3.4.1, Java 21, Gradle, JPA/Hibernate.
*   **Database**: PostgreSQL 16 (with Flyway for migrations).
*   **Caching & Idempotency**: Redis 7.
*   **Broker**: RabbitMQ 3 (AMQP).
*   **Testing**: JUnit 5, Mockito, Testcontainers (Postgres, Redis, RabbitMQ).
*   **Next Phase Frontend**: React 19, TypeScript, Vite, Tailwind CSS, Recharts.

---

## 3. Directory Layout
```
F:/Projects/finflow/
├── .github/workflows/
│   └── ci.yml                     # GitHub Actions CI pipeline
├── src/
│   ├── main/
│   │   ├── java/com/finflow/
│   │   │   ├── config/            # SecurityConfig, RabbitMQConfig, MetricsConfig
│   │   │   ├── common/            # MetricsService
│   │   │   ├── exception/         # RFC 7807 Exception handler
│   │   │   ├── ledger/            # Double-entry Ledger entity & repository
│   │   │   ├── merchant/          # Merchant & ApiKey controllers and entities
│   │   │   ├── messaging/         # EventPublisher
│   │   │   ├── payment/           # Payment entity, service & IdempotencyService
│   │   │   ├── security/          # ApiKeyAuthFilter, MdcFilter, RateLimiterService
│   │   │   ├── settlement/        # SettlementService & SettlementWorker
│   │   │   ├── util/              # Crypto & locking utilities
│   │   │   └── webhook/           # Webhook endpoints & WebhookDeliveryService
│   │   └── resources/
│   │       ├── db/migration/      # Flyway SQL migrations (V1__init, V2__hardening)
│   │       └── application.yml    # Application parameters
│   └── test/                      # Service Unit and Testcontainers Integration tests
├── build.gradle                   # Gradle dependencies and JaCoCo coverage config
├── docker-compose.yml             # Local service containers setup
└── README.md                      # Public documentation
```

---

## 4. Current Stage & Features
The backend is **feature-complete and production-hardened**. All unit tests pass cleanly, and JaCoCo coverage reports are configured.

### Hardened Production Upgrades Completed:
1.  **Database (Flyway V2)**: Adds missing indexes on all foreign key columns to eliminate table scans, and configures strict `CHECK` constraints on amounts, ledger debits/credits, and wallet balances.
2.  **RabbitMQ Manual ACKs**: Worker listeners operate under `acknowledge-mode: manual`. Message ACKs (`basicAck`) are executed *only* after database transactions commit. Poison messages or exhausted retries are rejected directly to the DLQ (`basicReject(requeue=false)`).
3.  **RabbitMQ Retry Topology**: Implements a structured delayed retry circuit for payments: `Main Queue` → `Retry Queue (with TTL)` → `Main Queue` → `DLQ` (up to 3 retries with exponential backoffs).
4.  **Webhook Signature & Replay Protection**: Webhook headers include `X-FinFlow-Signature` and `X-FinFlow-Timestamp`. The signature is computed over `timestamp + "." + payload` using HMAC-SHA256. Webhooks older than 5 minutes are rejected. Exponential backoffs include randomized jitter (0-1000ms) to prevent thundering herd scenarios.
5.  **Distributed Tracing**: `MdcFilter` injects `traceId`, `requestId`, and `correlationId` into the logging context for every request. Tracing variables are passed across AMQP message headers and re-extracted in background workers.
6.  **Redis Idempotency Ownership**: Redis locks use unique UUID tokens. Deletions and updates verify token ownership using atomic Lua scripts to prevent different request threads from clearing each other's locks.
7.  **Dynamic Rate Limiting**: The sliding window rate limit Lua script query ZSET oldest score (`ZRANGE key 0 0 WITHSCORES`) to calculate remaining wait time and dynamically set the HTTP `Retry-After` header.
8.  **Metrics & Actuator**: Micrometer metrics track successes, failures, queue depths, rate-limiting hits, and double-entry imbalances. All actuator endpoints (health, prometheus, metrics) are exposed.

---

## 5. API Contracts

### 🔐 Security
Secure headers: `X-API-KEY: <merchant_api_key>` (validates via SHA-256 hashed comparisons).

### 1. Merchant Registration (Public)
*   **Method**: `POST /api/v1/merchants`
*   **Request Body**:
    ```json
    {
      "businessName": "AutoPrint",
      "email": "billing@autoprint.com"
    }
    ```
*   **Response (201 Created)**:
    ```json
    {
      "id": "merchant-uuid",
      "businessName": "AutoPrint",
      "email": "billing@autoprint.com",
      "apiKey": "ff_live_raw_api_key..."
    }
    ```

### 2. Wallet Operations (Secured)
*   **Top-up**: `POST /api/v1/wallets/topup` (credits customer pre-funded wallet, debits platform suspense account, posts balanced ledger entries).
    ```json
    {
      "customerRef": "student_007@college.edu",
      "amount": 100.00,
      "currency": "INR"
    }
    ```
*   **Balance Query**: `GET /api/v1/wallets/{customerRef}`

### 3. Payment Operations (Secured)
*   **Initiate**: `POST /api/v1/payments` (creates PENDING status, registers idempotency key, publishes AMQP event).
    ```json
    {
      "amount": 35.50,
      "currency": "INR",
      "paymentMethod": "WALLET",
      "customerRef": "student_007@college.edu",
      "idempotencyKey": "unique-client-uuid"
    }
    ```
*   **Query**: `GET /api/v1/payments/{paymentId}`
*   **List (Paginated)**: `GET /api/v1/payments?page=0&size=20`

### 4. Webhook Registration (Secured)
*   **Register Endpoint**: `POST /api/v1/webhooks`
    ```json
    {
      "url": "https://callback.autoprint.com/payments",
      "secret": "merchant-signing-secret"
    }
    ```
*   **List Endpoints**: `GET /api/v1/webhooks`

---

## 6. Merchant Dashboard & Developer Console

The **FinFlow Merchant Dashboard** is fully implemented and integrated. It resides in the `dashboard/` directory and serves as a high-fidelity console (matching premium designs like Stripe or Razorpay) enabling merchants to monitor settled revenue trends, audit double-entry ledger postings, register signed webhooks, and check live system health metrics.

### Frontend Console Stack:
*   **Core**: React 19 + TypeScript + Vite.
*   **Styling**: Custom CSS and utility-based Tailwind classes supporting Light, Dark, and System theme synchronization.
*   **Data Fetching**: TanStack Query (React Query) utilizing a centralized Axios client with request interceptors to inject headers.
*   **Charts**: Recharts for visualizing revenue timelines, payments status distributions, and Actuator metrics.

### Key Console Features:
1.  **Overview Dashboard**: Visualizes revenue statistics, wallet counters, and payment distribution curves.
2.  **Payments Audit Drawer**: Clicking any payment row displays a timeline of lifecycle events, balanced double-entry database postings (`debitAmount = creditAmount`), and webhook retry delivery status logs.
3.  **Customer Wallets Portal**: Wallet lookup search bar and a suspense top-up credits checkout wizard.
4.  **Double-Entry Journals**: Displays complete accounting entries and computes running balances.
5.  **Observability Telemetry Dashboard**: Real-time polling line charts tracking payment request throughput, rate limit hit counts, and RabbitMQ queue depth directly from Spring Actuator.
6.  **API Integration Sandbox**: Interactive developer sandbox providing Swagger playground links and copyable cURL commands with random idempotency keys.
7.  **Auto-Authentication Mode**: If `VITE_MERCHANT_API_KEY` is present in `dashboard/.env`, the dashboard automatically skips the login/connect screen and authenticates the session instantly.

---

## 7. Added Backend API Endpoints (to support Dashboard UI)

1.  **Merchant Profile Detail**: `GET /api/v1/merchants/me`
    *   **Authorization**: `X-API-KEY` required.
    *   **Returns**: Receivable balance, computed reserves balance (10% of receivable balance), active api key prefixes list, registered webhook counts, and settlement schedules.
2.  **Ledger Journal Query**: `GET /api/v1/ledger`
    *   **Authorization**: `X-API-KEY` required.
    *   **Params**: `page`, `size`, and optional `paymentId` filter.
    *   **Returns**: Paginated list of balanced double-entry ledger entries. Optimized with a Hibernate `JOIN FETCH le.payment` to prevent N+1 lazy-load select queries.

---

## 8. Deployment Configurations
*   **Vite Proxy**: Pre-configured in `vite.config.ts` to redirect `/api/` and `/actuator/` traffic to the backend, avoiding browser CORS restrictions.
*   **Docker Containerization**:
    *   **Frontend Dockerfile**: Multi-stage Node build serving compiled assets via Nginx. Includes gzip compression, browser static caching (1 year), and strict security headers (`X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, and `Content-Security-Policy`).
    *   **Backend Dockerfile**: Compiles Gradle binaries to a lightweight JRE Alpine runner.
    *   **Compose Orchestration**: Binds PostgreSQL, Redis, RabbitMQ, Backend, and Nginx Frontend on a secure network. Boot dependencies are governed by database/broker service health checks.
    *   **.dockerignore**: Excludes `node_modules`, `dist`, and Gradle build cache directories to speed up image creation 100x.

