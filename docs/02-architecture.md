# Architecture

```
React SPA (Vite, :5173)
   │  REST/JSON, /api/v1  (dev proxy)
Spring Security (session cookie, CSRF) in front of
Spring Boot modular monolith (:8080)
   ├─ claim      caseload, lifecycle, reserve, payments, timeline
   ├─ document   upload and download
   ├─ messaging  repairer messages, outbox dispatcher ──► RepairerGateway (simulated)
   └─ common     errors, request identity
   │                         │
H2 file database        ./data/documents
```

One deployable. Packages are split by feature so messaging or documents can be extracted later.

## Backend package structure
Package by feature, with layers inside each feature. A feature has only the layers it needs.

```
com.protectyou.claims
  adjuster/   controller  service  repository  entity  dto
  claim/      controller  service  repository  entity  dto  mapper
  document/   controller  service  repository  entity  dto  mapper  storage
  messaging/  controller  service  repository  entity  dto  mapper  gateway
  common/     config  exception
```

| Layer | Responsibility |
|-------|----------------|
| controller | HTTP mapping and input validation; calls services only |
| service | Use cases and transaction boundaries |
| repository | Persistence; private to its feature |
| entity | Entities and business rules |
| dto | Request and response shapes; no entities |

`ArchitectureTest` fails the build if a controller reaches a repository, an entity reaches the web
layer, or one feature uses another's repository. Other features reach claims through
`ClaimActivityService`. JPA relations may still point at another feature's entity (a claim has an
assignee).

## Synchronous and asynchronous
| Operation | Mode | Why |
|-----------|------|-----|
| Reads, status, reserve, payment | Sync | The adjuster needs the outcome before moving on. |
| Document upload | Sync | Small files (10 MB cap); immediate confirmation. |
| Repairer message delivery | Async (outbox) | A slow or failing partner must not block the adjuster. |

## Failure handling
| Failure | Handling |
|---------|----------|
| Two adjusters edit one claim | Writes carry `expectedVersion`; mismatch gives 409 `STALE_CLAIM`. JPA `@Version` covers the race between check and commit. |
| Partial write | Claim change and timeline event share one transaction. |
| File saved but database insert fails | The file is deleted on rollback. A crash in between can leave an orphan file, never a record without a file. |
| Client retries a payment or message | Unique `requestId`; the original result is returned. |
| Repairer gateway fails | Retried up to 3 times with delay, then `FAILED` with manual retry. |
| Repairer gateway hangs | Cut off after 3 s; counts as a failed attempt. |
| Repairer keeps failing | Circuit opens for that partner for 30 s; its messages wait without using attempts. |
| Database pool exhausted or unreachable | Request fails within 3 s with 503 `SERVICE_UNAVAILABLE`. |
| Slow or lost response in the UI | Timeout, visible error with retry; writes are never auto-retried. |
| Stale screen | Refetch on focus and every 30 s; 409 triggers a reload of the claim. |

Connections are pooled by HikariCP (at most 10). Partner calls run outside database transactions,
so a slow partner holds no connection. A timed-out call may still have reached the partner, which is
one more reason the message id is sent.

Delivery is **at least once**: a crash after the gateway accepts but before the status is saved
resends the message. The message id is passed to the gateway so a real partner can de-duplicate.
The dispatcher assumes a single instance.

## Frontend structure and state
| State | Where | Why |
|-------|-------|-----|
| Server data | TanStack Query | Caching, refetch, loading and error states |
| Filters, sort, page | URL query string | Reload, back button, shareable links |
| Form input | Component `useState` | Local and short-lived |
| Acting adjuster | React context + `localStorage` | Needed by every request |

Screens: **Caseload** (summary tiles, filters, table) and **Claim detail** (header and actions,
then Overview, Financials, Documents, Messages, Timeline).

## Testing
- Unit: lifecycle and money rules (no Spring).
- Integration: API against in-memory H2, including 409, 422 and idempotency.
- Frontend: component tests for the behaviour an adjuster depends on.
