# Architecture decision records

## ADR-1: Java 17 and Spring Boot 3.5
**Context:** The brief allows .NET or Java; the candidate chose Java 17 and Spring Boot.
**Consequence:** Mature validation, transactions and testing. Boot 4 was not considered for this
exercise; 3.5 is a well-known line with Java 17 support.

## ADR-2: React with TypeScript and Vite
**Context:** React was chosen by the candidate. Adjusters work in data-dense screens with frequent
partial updates.
**Alternatives:** Angular (more built in, more ceremony for two screens); server-rendered pages
(simpler, weaker for in-place actions and live delivery status).
**Consequence:** Small dependency set; data fetching needs a library (TanStack Query).

## ADR-3: Modular monolith
**Alternative:** Separate claim, document and messaging services.
**Why not:** One team, one database, and cross-service consistency problems with no payoff yet.

## ADR-3a: Package by feature, layers inside
**Alternative:** Package by layer (all controllers together), or flat feature packages (the first
version).
**Why:** A change usually stays inside one feature, and the layers make responsibilities visible.
**Layout:** `adjuster`, `claim`, `document`, `messaging` and `common`. Features use `controller`,
`service` (interface plus `Impl`), `repository`, `entity`, `dto` and, where needed, `mapper`,
`storage` or `gateway`. Request bodies are `*Request` and response bodies `*Response`, one request
type per operation.
**Enforced by ArchUnit:** controllers do not use repositories; controllers and DTOs do not depend on
JPA entities; services do not depend on controllers; each feature's repositories are private to it;
nothing outside a service implementation depends on an `Impl` class.
**Cost:** More folders, and some classes had to become public; ArchUnit rules replace the lost
package privacy. Each service interface has one implementation. Boundaries are not total: claim
entities hold JPA relations to `Adjuster`, and `AdjusterService` returns that entity.

## ADR-4: H2 file database with Flyway
**Alternative:** PostgreSQL.
**Why:** A reviewer can run it with no database install. Schema is versioned SQL.
**As built:** H2 is the only database, in a file under `./data` (tests use it in memory). Hibernate
only validates the schema; Flyway owns it. There is no PostgreSQL driver or configuration.
**Cost:** H2 is not production grade and differs from PostgreSQL. Moving means a new driver,
checking migrations (the seed data uses `DATEADD`), and Testcontainers tests.

## ADR-5: Optimistic locking with an explicit expectedVersion
**Alternative:** Pessimistic locks or last-write-wins.
**Why:** Conflicts are rare; silent overwrite of a reserve is unacceptable.
**How:** Status, reserve and payment requests carry `expectedVersion`. The service compares it with
the claim's version, and JPA `@Version` catches writes that race past that check. Both return 409
`STALE_CLAIM`, and the UI reloads the claim.
**In the UI:** The reserve and payment forms and the status actions keep the version seen when
editing began, and block the action until the adjuster confirms if it has moved. A status button
clicked without typing a reason sends the version currently on screen.
**Trade-off:** No locks are held while an adjuster is thinking, but the loser of a conflict must
review and resubmit. Pessimistic locks would avoid that at the cost of blocking and lock expiry.
**Not covered:** Documents and messages update the claim's last-activity time without raising its
version, so they do not block editors.

## ADR-6: Database outbox for repairer messages
**Alternative:** Message broker, or calling the partner inside the request.
**Why:** Survives restarts without extra infrastructure.
**Client retries:** The browser keeps the `requestId` of an unconfirmed payment, message or upload
for the life of the tab, so sending the same content again after a reload is not applied twice.
**How:** The request only saves a `PENDING` message. A scheduler runs every 2 s, takes up to 20 due
messages and sends them one at a time, outside any database transaction.
**Failure:** A failed or timed-out call uses one of 3 attempts (next tries after 5 s, then 10 s),
after which the message is `FAILED`. An adjuster can retry a `FAILED` message, which resets the
count. An open circuit or full call pool postpones the message without using an attempt, so it can
stay `PENDING` for as long as that lasts.
**Duplicates:** `requestId` stops the same message being queued twice. Delivery itself is
at-least-once: a crash after sending but before saving sends again. The message id is passed to the
gateway so that a partner could discard repeats; the simulation does not.
**Integration:** Simulated. No email or HTTP call leaves the application. Addresses at
`unreliable.example` always fail and at `slow.example` hang.
**Cost:** At-least-once delivery, polling delay, single dispatcher instance.

## ADR-7: Polling instead of WebSockets
**Why:** 30 s freshness suits a caseload; pending messages poll every 3 s.
**Scope:** Caseload, claim, timeline and messages poll. TanStack Query also refetches when the
window regains focus.
**Frontend behaviour:** Screens show loading and error states. A failed read is retried once unless
it is a 4xx; writes are never retried automatically. Requests time out after 10 s (uploads 120 s).
Payment, rejection and closing ask for confirmation. Successful writes show a message. A 401
returns to sign-in and clears cached data.
**Cost:** Some wasted requests. An open claim or caseload keeps the session from idling out.

## ADR-8: Resilience4j around the partner gateway; HikariCP for connections
**Choice:** Time limit, bounded call pool and per-partner circuit breaker from Resilience4j.
No retry module, because the outbox already retries and two layers would multiply calls.
**Alternative:** Hand-written timeouts (no breaker), or annotations through the Spring starter.
**Settings:** 3 s time limit; at most 4 concurrent calls, with no queue; a breaker per recipient
address over the last 10 calls (at least 5) that opens at 50% failures for 30 s, then allows one
trial call. The pool and time limiter protect the dispatcher, not adjuster requests.
**Pooling:** HikariCP is Spring Boot's default and also pools H2; limits are set in
`application.yml` and should be re-sized from load tests on PostgreSQL.
Maximum 10, minimum idle 2, connection timeout 3 s, validation timeout 2 s, maximum lifetime 30 min,
leak warning after 10 s. JPA queries have a 5 s timeout.
**Database unavailable:** Failure to get a connection or a query timeout returns 503
`SERVICE_UNAVAILABLE`. No automated test exercises this path.
**Cost:** Two libraries; circuit state is in memory and per instance.

## ADR-9: Spring Security with a server-side session
**Choice:** Form login, HttpOnly SameSite=Strict session cookie, CSRF token, BCrypt passwords.
**Alternative:** JWT in the browser; or an external identity provider (OIDC).
**Why:** The UI and API share an origin. A session can be ended on the server and no token is
readable from JavaScript. OIDC is the right production answer but cannot be run by a reviewer
without extra infrastructure.
**How:** Sessions expire after 30 minutes idle. Writes echo the `XSRF-TOKEN` cookie in a header.
The acting adjuster comes from the session, never from the request.
**Demo limits:** Seeded users share a demo password set in `application.yml`; only its hash is
stored in the database. The server listens on localhost over plain HTTP, and the cookie is not
marked Secure.
**Access:** Authentication says who is acting; what they may reach is ADR-15.
**Cost:** Session state lives in one instance. No roles, lockout or rate limiting.

## ADR-10: Money as BigDecimal with two decimal places
**Choice:** `BigDecimal` in Java and `DECIMAL(15, 2)` for reserve, paid and payment amounts. A
database check keeps `0 <= paid <= reserve`.
**Why:** Exact decimal arithmetic; two places cover the amounts handled here.
**Rounding:** None is performed. Input with more than two decimal places or more than 13 integer
digits is rejected.
**Currency:** One per claim. Exposure is totalled per currency and never converted.
**Cost:** Every currency is treated as having two places. The browser handles amounts as JavaScript
numbers for input and display; all calculations that are saved happen on the server. Sorting by
outstanding compares raw numbers across currencies.

## ADR-11: Claim lifecycle enforced in the entity
**Choice:** `ClaimStatus` lists the legal moves and `Claim` applies the rules. Other moves return 422.

| From | To |
|------|----|
| `NEW` | `UNDER_REVIEW` |
| `UNDER_REVIEW` | `AWAITING_INFO`, `APPROVED`, `REJECTED` |
| `AWAITING_INFO` | `UNDER_REVIEW`, `REJECTED` |
| `APPROVED` | `CLOSED`, `UNDER_REVIEW` |
| `REJECTED` | `CLOSED`, `UNDER_REVIEW` |
| `CLOSED` | `UNDER_REVIEW` (reopen) |

**Rules:** A reason is required to reject, request information, send back to review or reopen.
Rejecting or closing needs nothing outstanding. Payments need `APPROVED`. The reserve cannot change
on a `CLOSED` or `REJECTED` claim, or fall below the amount paid. A `CLOSED` claim accepts no new
documents or messages (including message retries); existing ones stay readable. Recording that
activity is a conditional update, so it cannot slip in while the claim is being closed.
**Why:** One place to read and test the rules; the UI offers only the moves the server returns.

## ADR-12: One transaction per write; reserve history in the timeline
**Choice:** Status, reserve and payment operations each run in one transaction that updates the
claim and appends a `claim_event`; a payment also inserts a `payment` row. All commit or none do.
**Retries:** A repeated payment `requestId` with the same claim, amount and reference returns the
claim without paying again. Different content returns 409. A unique constraint stops two
simultaneous inserts.
**History:** The claim holds only the current reserve. Each change is recorded as a timeline entry
with actor, time and a text description (old amount, new amount, reason).
**Cost:** There is no structured reserve-history table, so past reserves cannot be queried or
reported reliably. The timeline is append-only because no code edits it, not by database control.

## ADR-13: Documents on the local filesystem
**Alternative:** Database BLOBs or object storage.
**Choice:** Bytes under a generated name in `./data/documents`; metadata in the database.
**Checks:** PDF, PNG or JPEG, decided by the file's first bytes; 10 MB limit (413 above it); the
client's file name is sanitised and never used as a path. Downloads are sent as attachments with
`nosniff`. New uploads are refused on `CLOSED` claims.
**Duplicates:** An optional `requestId` makes a retry safe by comparing claim, file name and size,
not content. The same file uploaded as a new request is stored again.
**Consistency:** The file is deleted if the transaction rolls back. A process crash in between can
leave an orphan file.
**Cost:** Single machine; no virus scanning, encryption or backup.

## ADR-14: Caseload sorting
**Choice:** Server-side sorting by last update (default, newest first), report date, priority
(`HIGH`, `MEDIUM`, `LOW`) or outstanding amount. Ties are broken by claim id, ascending, so paging
is stable. Pages are limited to 100.
**Stale claims:** A claim is stale when it is not `CLOSED` or `REJECTED` and unchanged for 7 days.
It is flagged and counted; "longest untouched" is the last-update sort ascending.
**Not modelled:** Claims have no due date, so there is no overdue rule.

## ADR-15: Only the assigned adjuster may access a claim
**Choice:** Every claim operation requires the signed-in adjuster to be the claim's assignee. One
class, `ClaimAccess`, decides this for claims, documents and messages. Documents and messages
addressed by their own id are resolved to their claim first.
**Alternative:** Anyone views, only the assignee changes; or role-based access with supervisors.
**Why:** Claimant, financial and document data should reach only the person handling the claim.
Read-only access for others would still expose it, and there is no requirement that defines roles.
**Not disclosed:** Another adjuster's claim returns the same 404 as a missing one. Ownership is
checked before version, status and request id, so those cannot reveal that a claim exists.
**Lists:** The server filters by the signed-in adjuster; the client cannot name one. The "Everyone"
view was removed.
**Cost and limits:** No cover for absence, no team view and no reassignment. The check is in the
service layer, not the database, so a new endpoint must call it. A request id is unique across all
claims, so reusing one returns 409, which shows only that the id was used. The background message
dispatcher runs without a user and delivers messages queued by the owner.

## Known unresolved gaps
- No roles, supervisor access, reassignment or authority limits (ADR-15).
- No login rate limiting or lockout.
- An unconfirmed write is only remembered in the same browser tab. After closing it, entering the
  same payment again would apply it again; the server does not require unique payment references.
- Reserve history is text in the timeline only.
- One application instance only: dispatcher, circuit state and sessions are local.
- No real partner integration.
