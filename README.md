# ProtectYou Claims Workbench

A workbench for claims adjusters: caseload and exposure, claim review, status changes, reserve and
payments, documents, and messages to partner repairers. Java 17 / Spring Boot 3.5 and React /
TypeScript.

Each adjuster works only on the claims assigned to them; anyone else's is reported as not found.

## Run locally

Prerequisites: **JDK 17** (`JAVA_HOME` set) and **Node.js 22.22.2+, 24.15+ or 26+**. No Maven or
database install is needed. The first run downloads dependencies.

Terminal 1, the API on http://localhost:8080:

```sh
cd backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

Terminal 2, the UI on http://localhost:5173:

```sh
cd frontend
npm ci
npm run dev
```

Sign in as `asha`, `ben` or `citra`, password `claims-demo`. These are demo credentials, set by
`app.security.demo-password`.

Demo data is created on first start. To reset it, stop the API and delete `backend/data`.

## Tests

```sh
cd backend && ./mvnw test                  # domain rules and API integration tests
cd frontend && npm test && npm run build   # component tests and type check
```

## Five-minute demo
1. Sign in as `asha` and see open claims, stale claims and outstanding exposure per currency.
2. Open `CLM-0003` (approved). Under Financials, record a payment and check the Timeline.
3. Try to close it while money is outstanding: the server refuses and says why.
4. Open `CLM-0005`, then Messages. Send to *Lion City Auto* (delivered) and to *Offline Motors*
   (retries, fails, can be retried).
5. Open one claim's Financials in two tabs. Type a new reserve in the second without saving, save a
   different one in the first, then return: it warns you and blocks saving. No silent overwrite.

## Key design decisions
| Decision | Why |
|----------|-----|
| Modular monolith, packages by feature | One team and database; no distributed consistency to manage yet |
| Rules live in the `Claim` entity and `ClaimStatus` | Testable without Spring; one place to read them |
| `expectedVersion` plus JPA `@Version` | Prevents lost updates on money and status |
| Forms keep the version seen when typing began | A background refresh must not defeat the check above |
| `requestId` on payments and messages | Retrying is safe |
| Database outbox for repairer messages | A slow partner never blocks the adjuster |
| Exposure shown per currency | No FX source, so no blended total |
| TanStack Query and URL state, no global store | Most state is server data; filters survive reload |
| H2 file database with Flyway | Zero-install review; schema is versioned |

Details: [requirements](docs/01-requirements.md) · [architecture](docs/02-architecture.md) ·
[data model](docs/03-data-model.md) · [API contract](docs/api-contract.md) ·
[decision records](docs/04-decisions.md) · [AI Working Journal](AI_WORKING_JOURNAL.md)

## Known gaps, in the order I would tackle them
1. **Access control beyond ownership.** An adjuster sees and changes only the claims assigned to
   them. There are no roles, supervisors, authority limits or reassignment, so a claim cannot be
   covered when its owner is away. Also missing: single sign-on, login rate limiting and lockout,
   password management, HTTPS. An open tab keeps its session alive because the screens refresh
   themselves.
2. **PostgreSQL** with Testcontainers instead of H2.
3. **Generated API types** from an OpenAPI description; today the TypeScript types are hand-kept.
4. **End-to-end browser tests** and wider frontend coverage.
5. **Workflow:** claim assignment, adjuster notes, inbound repairer replies, claim intake.
6. **Documents:** virus scanning, object storage, orphan-file cleanup, inline preview.
7. **Messaging:** a real partner client; row locking and shared circuit state for more than one instance.
8. **Operations:** structured logs, correlation ids, health and metrics, CI.
9. The timeline and document lists are not paginated.

## Assumptions
The brief mentions a separate backend team but also asks for both halves; both are built here. The
six markets (SG, HK, AU, MY, TH, ID) and all data are fictional. See
[requirements](docs/01-requirements.md).
