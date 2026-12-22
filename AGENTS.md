# FinCore Backend — Agent Facts

- **Purpose:** Spring Boot API for the FinCore synthetic banking simulator (demo profiles/session/CSRF, accounts, owner-scoped idempotent transfers + `GET /api/v1/transfers/by-key/{key}`, beneficiaries, statements, insights). Synthetic only.
- **Stack:** Spring Boot `3.5.16`, Java `17` target, Spring Security, JPA, Flyway, H2 (`MODE=PostgreSQL`), optional `postgres` profile, JaCoCo gates, Maven `3.9.16`.
- **Ports:** API `127.0.0.1:5502` (allows frontend `127.0.0.1:5501`); Playwright E2E runs on `5504` / `5503`.
- **Model file:** Public UI copy lives in companion `../fincore-frontend/public/fincore-model.json`; API owns profiles, roles, accounts, balances, transfers, and ledger entries.
- **Money:** Integer minor units (`*Minor`, USD cents); debit, credit, and audit records commit atomically in one transaction.
- **Commands:**
  - `mvn -B -ntp -Dspring.profiles.active=test verify` (or `mvn -B -Dspring.profiles.active=test test jacoco:report@report jacoco:check@check` when port `5502` jar is active)
  - `sh scripts/check-source-lines.sh` (120-column Java source check)
  - `mvn spring-boot:run` (`local` profile on `127.0.0.1:5502`)
- **Docs:** [README.md](README.md), [docs/architecture.md](docs/architecture.md), [docs/openapi.yaml](docs/openapi.yaml), [SECURITY.md](SECURITY.md), historical blueprint at [docs/history/agents-blueprint.md](docs/history/agents-blueprint.md).
