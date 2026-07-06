# Changelog

All notable changes to the FinFlow Payment Processing Platform project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.2.0] - 2026-07-06
### Added
*   **`RateLimitExceededException`**: Introduced a dedicated exception class for the Redis sliding-window rate limiter, carrying a `retryAfterSeconds` field for downstream use.
*   **`429 Too Many Requests` Error Handler**: Added `handleRateLimitExceeded` to `GlobalExceptionHandler`, returning RFC 7807 `ProblemDetail` with a `Retry-After` HTTP header. Previously rate-limit violations fell through to the generic `500 Internal Server Error` handler.
*   **Actuator `/info` Endpoint**: Populated the `/actuator/info` response with application metadata (name, version, description, maintainer, features) so ops tooling can identify the running service without inspecting source code.

---

## [1.1.0] - 2026-07-03
### Added
*   **Vite React Merchant Console**: Developed a premium React 19 visual dashboard interface.
*   **Security Environmental Credentials Fallback**: Enabled pre-loaded API Key authentication support from `.env` configuration file to auto-login.
*   **Hibernate N+1 Query Optimizations**: Switched double-entry ledger listings to utilize JPQL `JOIN FETCH` queries, converting N+1 selects into single queries.
*   **Observability Metrics Polling Hardening**: Integrated native React Query `refetchInterval` to halt metrics queries when browser tabs are hidden, preventing background network resource leaks.
*   **Nginx Static Server Caching & Compression**: Hardened web Nginx configs to enable gzip and 1-year browser cache headers.

### Fixed
*   **Spring Autowired Constructor Resolution**: Resolved constructor ambiguity crashes in `WebhookDeliveryService` by explicitly adding the `@Autowired` directive.
*   **Public Onboarding Bypass**: Modified `ApiKeyAuthenticationFilter` to ensure public `POST /api/v1/merchants` bypasses header validation checks, resolving registration blocks.

---

## [1.0.0] - 2026-07-02
### Added
*   **Production Hardening**: Setup Flyway V2 migrations, database row pessimistic locks sequencing, and custom Micrometer Prometheus dashboards.
*   **Signed Webhooks**: Hardened callbacks signature validation headers using HMAC-SHA256 over `timestamp + "." + payload`.
*   **Idempotency Ownership Controls**: Created atomic Lua scripts to verify unique thread Redis lock deletion tokens.
*   **Sliding Window Rate Limiter**: Added Redis ZSET limiter carrying dynamic `Retry-After` HTTP headers.
*   **manual AMQP ACKs**: Formulated transactional manual acknowledgments post-commit.
*   **GitHub Actions CI**: Set up workflow test container validations.
