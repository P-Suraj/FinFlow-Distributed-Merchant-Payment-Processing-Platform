# 💳 FinFlow — Distributed Merchant Payment Processing Platform

FinFlow is a robust, production-quality, internal Merchant Payment Processing Platform. It manages the complete lifecycle of merchant payments while guaranteeing **correctness, consistency, idempotency, auditability, and reliability** as first-class properties.

FinFlow serves as a middleware platform that merchant applications (e.g. retail shops, digital services) integrate with to offload payment complexity, stored-value customer wallets, platform cash registers, and double-entry accounting journals.

---

## 🏗️ System Architecture & Design

FinFlow uses clean architectural boundaries, separating merchant business operations from the payment ledger and settlement state machines.

```mermaid
graph TD
    User([Merchant / Client App]) -->|HTTP REST + X-API-KEY| API[Spring Boot REST API]
    API -->|Acquire Lock / Set TTL| Redis[(Redis Idempotency & Rate Limiter)]
    API -->|Save PENDING Payment| Postgres[(PostgreSQL Database)]
    API -->|Publish payment.created| RabbitMQ[[RabbitMQ Broker]]
    
    RabbitMQ -->|Consume event| Worker[Async Settlement Worker]
    Worker -->|1. Order Locks: Platform -> Wallet -> Merchant| LockManager[Pessimistic Row Locking]
    Worker -->|2. Verify Funds & Post Debits/Credits| Ledger[Double-Entry Accounting Journal]
    Worker -->|3. Update status to SETTLED| Postgres
    Worker -->|4. Publish webhook.delivery| RabbitMQ
    
    RabbitMQ -->|Consume event| WebhookSender[Signed Webhook Dispatcher]
    WebhookSender -->|HTTPS Signed Post| CallbackURL[Merchant Webhook URL]
```

### Core Design Principles:
1.  **Balanced Double-Entry Ledger**: Balance updates never occur in isolation. Every financial operation yields matching debit and credit entry rows. The reconciliation equation `SUM(debits) - SUM(credits) = 0` is strictly enforced.
2.  **Pessimistic Concurrency Controls**: To prevent race conditions on balance adjustments (such as simultaneous wallet checkouts), the database acquires row-level write locks (`SELECT ... FOR UPDATE`). Deadlocks are prevented by sorting locks strictly by entity priority:
    `PlatformAccount (1) -> Wallet (2) -> Merchant (3)`
3.  **Distributed Idempotency Layer**: Employs Redis atomic `SETNX` locks with unique token ownership checks using Lua scripts to guarantee safe, single-execution payment flows.
4.  **Reliable Webhook Delivery**: Webhooks are signed with a hash signature using HMAC-SHA256. Delivery failures trigger an exponential backoff retry (2s, 4s, 8s, 16s) using RabbitMQ Dead Letter Exchanges.

---

## 🔄 Payment Processing Lifecycle

```mermaid
sequenceDiagram
    autonumber
    actor MerchantApp as Merchant Application
    participant API as FinFlow Payment API
    participant Cache as Redis Idempotency
    participant DB as PostgreSQL Database
    participant Broker as RabbitMQ Broker
    participant Worker as Settlement Worker

    MerchantApp->>API: POST /api/v1/payments (Idempotency-Key)
    API->>Cache: Acquire unique lock token (NX EX 5m)
    Cache-->>API: Success (New request)
    API->>DB: Save Payment (Status: PENDING)
    API->>Broker: Publish payment.created event
    API->>Cache: Update key to payment_id (EX 24h)
    API-->>MerchantApp: Return 200 OK (PENDING status)

    Broker->>Worker: Consume payment.created event
    Worker->>DB: Acquire Pessimistic Locks on Accounts (sorted ordering)
    Note over Worker,DB: Verify wallet balance & adjust accounts
    Worker->>DB: Save balanced double-entry LedgerEntries
    Worker->>DB: Update Payment (Status: SETTLED)
    Worker->>Broker: Publish webhook.delivery event
    Worker-->>Broker: Acknowledge message (manual ACK)
```

---

## 🛠️ Technology Stack
*   **Backend Framework**: Spring Boot 3.4.1 (Java 21, Gradle)
*   **Database**: PostgreSQL 16 (Flyway migrations)
*   **Cache & Rate Limiting**: Redis 7 (ZSET sliding window limiters)
*   **Message Broker**: RabbitMQ 3 (AMQP topologies)
*   **Telemetry**: Micrometer & Spring Actuator
*   **Frontend Console**: React 19, TypeScript, Vite, Tailwind CSS, TanStack Query, Recharts

---

## 🖥️ Merchant Dashboard Console

FinFlow includes a premium developer and merchant console replicating visual interfaces of industry-leading fintech platforms (like Stripe or Razorpay) featuring full Light, Dark, and System theme synchronization.

```mermaid
graph TD
    Console([React Web App]) -->|Axios Headers Interceptor| Proxy[Vite / Nginx Reverse Proxy]
    Proxy -->|Proxy /api/v1| API[Spring Boot REST API]
    Proxy -->|Proxy /actuator| Actuator[Server Health & Metrics]
```

### Dashboard Core Modules:
*   **Overview Analytics**: Visualizes settled revenue metrics, active wallet totals, transaction volumes, and Recharts payment timelines.
*   **Audit Trail Ledger**: Interactive search of payments. Clicking any record slides open an **Audit Drawer** illustrating payment state transitions, balanced double-entry ledger database postings, and webhook retry callback logs.
*   **Stored-Value Wallets**: Balances lookup search panel and a pre-funding top-up checkout wizard.
*   **Telemetry Telemetry**: Real-time polling line chart tracking payment throughput, rate limit hit counts, and RabbitMQ queue depth directly from Spring Actuator.
*   **Interactive API Sandbox**: Copyable curl integration commands with automated random idempotency keys.

---

## 📦 Directory Structure
```
├── .github/workflows/         # CI/CD pipelines
├── src/main/java/com/finflow/
│   ├── config/                # Spring Configuration classes
│   ├── common/                # Telemetry & Micrometer Metrics
│   ├── ledger/                # Double-entry ledger layers
│   ├── merchant/              # Profiles & API key issuance
│   ├── payment/               # Payment lifecycle & state machine
│   ├── security/              # API Filter chains & Rate limiting
│   ├── settlement/            # RabbitMQ settlement workers
│   └── webhook/               # Callback signatures & Retry workers
├── src/main/resources/
│   └── db/migration/          # Flyway schema migrations
├── dashboard/
│   ├── src/
│   │   ├── auth/              # Secure Auth storage context
│   │   ├── api/               # Typed Axios query clients
│   │   ├── components/        # Reusable UI elements (Drawer, Toast)
│   │   ├── layouts/           # Light/Dark Sidebar template
│   │   └── pages/             # Dashboard modules
│   └── nginx.conf             # Production Nginx reverse-proxy
├── docker-compose.yml         # Local stack orchestration
└── README.md                  # Showcase documentation
```

---

## 🚀 Local Development Setup

### Prerequisite: Enable Docker Engine
Make sure **Docker Desktop** is installed and running on your system.

### 🐳 1. Single-Command Launch (Recommended)
You can build and start the entire stack (Database, Cache, AMQP broker, Java Backend, and React Nginx Console) using:
```bash
docker compose up --build -d
```
Once healthy, access these local addresses:
*   **Merchant Console**: [http://localhost:5173](http://localhost:5173)
*   **Swagger API Playground**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
*   **RabbitMQ Controller**: [http://localhost:15672](http://localhost:15672) (guest / guest)

### 💻 2. Manual Development Boot
If you want to run backend and frontend dev servers locally:
1.  **Start Services**:
    ```bash
    docker compose up -d postgres redis rabbitmq
    ```
2.  **Start Backend Application**:
    ```bash
    ./gradlew bootRun
    ```
3.  **Start React Dev Server**:
    ```bash
    cd dashboard
    npm install
    npm run dev
    ```
    *Open [http://localhost:5173](http://localhost:5173).*

---

## 🔐 API Authentication & Env Configuration

Secure endpoints require requests to carry the following authentication header:
`X-API-KEY: ff_live_...`

### Pre-Configured Console Access
The console is configured to read an active merchant API Key automatically from environment variables to bypass the login prompt on boot.
Create a `.env` file in the `dashboard/` directory:
```env
VITE_API_URL=/api
VITE_MERCHANT_API_KEY=ff_live_dfc52715acd59b16ba4f3f06a7860edf79b52262bc210bb4f0d6eeba57b74609
```

---

## 🧪 Testing Mappings
Run all test suites including Unit tests, concurrency race-condition locks validations, and Testcontainers integration pipelines:
```bash
./gradlew test
```

---

## 📄 License
This project is licensed under the **MIT License** - see the LICENSE file for details.

---

## 👤 Author
*   **Suraj Pandavula** - *Senior Backend Engineer & Creator* - [GitHub Profile](https://github.com/P-Suraj)
