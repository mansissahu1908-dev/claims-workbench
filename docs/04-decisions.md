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
**Cost:** More folders, and some classes had to become public; ArchUnit rules replace the lost
package privacy.

## ADR-4: H2 file database with Flyway
**Alternative:** PostgreSQL.
**Why:** A reviewer can run it with no database install. Schema is versioned SQL.
**Cost:** H2 is not production grade and differs from PostgreSQL. Moving means a new driver,
checking migrations, and Testcontainers tests.

## ADR-5: Optimistic locking with an explicit expectedVersion
**Alternative:** Pessimistic locks or last-write-wins.
**Why:** Conflicts are rare; silent overwrite of a reserve is unacceptable.

## ADR-6: Database outbox for repairer messages
**Alternative:** Message broker, or calling the partner inside the request.
**Why:** Survives restarts without extra infrastructure.
**Cost:** At-least-once delivery, polling delay, single dispatcher instance.

## ADR-7: Polling instead of WebSockets
**Why:** 30 s freshness suits a caseload; pending messages poll every 3 s.
**Cost:** Some wasted requests.

## ADR-8: Resilience4j around the partner gateway; HikariCP for connections
**Choice:** Time limit, bounded call pool and per-partner circuit breaker from Resilience4j.
No retry module, because the outbox already retries and two layers would multiply calls.
**Alternative:** Hand-written timeouts (no breaker), or annotations through the Spring starter.
**Pooling:** HikariCP is Spring Boot's default and also pools H2; limits are set in
`application.yml` and should be re-sized from load tests on PostgreSQL.
**Cost:** Two libraries; circuit state is in memory and per instance.
## ADR-9: Spring Security with a server-side session
**Choice:** Form login, HttpOnly SameSite=Strict session cookie, CSRF token, BCrypt passwords.
**Alternative:** JWT in the browser; or an external identity provider (OIDC).
**Why:** The UI and API share an origin. A session can be ended on the server and no token is
readable from JavaScript. OIDC is the right production answer but cannot be run by a reviewer
without extra infrastructure.
**Cost:** Session state lives in one instance. No roles, lockout or rate limiting.