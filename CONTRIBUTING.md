# Contributing to FinFlow

Thank you for your interest in contributing to FinFlow! We welcome contributions from developers of all skill levels to help make this payment platform more robust, performant, and secure.

---

## 🛠️ Local Development Setup

To begin contributing to the codebase:
1.  **Fork** the repository on GitHub.
2.  **Clone** your fork locally:
    ```bash
    git clone https://github.com/P-Suraj/FinFlow-Distributed-Merchant-Payment-Processing-Platform.git
    cd FinFlow-Distributed-Merchant-Payment-Processing-Platform
    ```
3.  Ensure you have **Java 21**, **Node.js 20+**, and **Docker Desktop** installed.
4.  Launch local container services:
    ```bash
    docker compose up -d postgres redis rabbitmq
    ```

---

## 🌿 Branch Naming Conventions

When creating branches, use descriptive prefixes to explain the purpose of your changes:
*   `feature/` — New product features or extensions (e.g. `feature/refund-endpoints`)
*   `bugfix/` — Fixing defects or security issues (e.g. `bugfix/rate-limiter-leak`)
*   `refactor/` — Improving code structure or maintainability without behavioral changes
*   `docs/` — Documentation updates (e.g. `docs/api-guide`)
*   `test/` — Adding unit or integration tests

Example branch name: `feature/pessimistic-lock-ordering`

---

## 💾 Commit Conventions

We strictly follow the **Conventional Commits** standard to maintain clean, readable commit histories. Commit messages must be structured as follows:

`<type>(<scope>): <description>`

### Supported Types:
*   `feat` — A new feature
*   `fix` — A bug fix
*   `docs` — Documentation-only changes
*   `style` — Code formatting, missing semi-colons, etc. (no business code changes)
*   `refactor` — Code refactoring without behavioral modifications
*   `perf` — Performance optimizations
*   `test` — Adding or updating test suites
*   `chore` — Updating build tasks, dependencies, or configuration settings

### Examples:
*   `feat(ledger): add pagination to double-entry ledger controller`
*   `fix(security): resolve constructor injection Autowired conflict`
*   `perf(database): utilize JOIN FETCH to eliminate Hibernate N+1 query loop`

---

## 📥 Pull Request Process

1.  Create your feature branch from `main`.
2.  Write unit and integration tests for all new behaviors.
3.  Ensure the entire test suite passes cleanly:
    ```bash
    ./gradlew test
    ```
4.  Commit and push your branch to your GitHub fork.
5.  Submit a Pull Request (PR) to the `main` branch of the upstream repository.
6.  Describe your changes in detail inside the Pull Request Template. 
7.  A maintainer will review your PR and merge it once approved.

---

## 📏 Coding Standards

### Java (Spring Boot)
*   **Encapsulation**: Keep fields private and expose them via getters/setters or constructor injection.
*   **Transactional Boundaries**: Always keep transactions as small and quick as possible. Never invoke external REST calls inside transactional blocks.
*   **Logging**: Use structured logs via SLF4J `log.info` or `log.error`. Never print API keys or passwords.

### TypeScript / React
*   **Strict Typing**: Do not use `any`. Define interfaces and records for all structures.
*   **State Decoupling**: Keep component rendering clean. Delegate network queries to TanStack Query hooks.
