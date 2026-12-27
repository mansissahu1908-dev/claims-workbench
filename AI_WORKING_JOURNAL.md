# AI Working Journal

Assistant: Claude Code. Entries record what actually happened, in order.

## Direction given by the candidate
1. Summarise the assessment brief.
2. Proceed with Java 17 + Spring Boot and React; document everything first; keep a commit history;
   meet all deliverables.
3. Choose winget for tooling and set the commit author.

## Log
### 1. Reading the brief
- AI noted a contradiction: "backend is being built by a separate team" versus "build both".
  Recorded as assumption A1.
- AI noted the submission contact is still a placeholder.

### 2. Environment
- No Git, Java, Maven or Node were present. Installed Git, Temurin 17 and Node LTS with winget.
  winget had no Maven package; Maven was downloaded from Apache and its SHA-512 checked.

### 3. Design before code
- AI proposed scope, data model, API contract and ADRs (see `docs/`). The candidate set the stack;
  the remaining choices are AI proposals **pending candidate review**.

The candidate then asked for the build to proceed; the entries below were made during it.

### 4. Backend: domain, then API
- Lifecycle and money rules were put in the `Claim` entity first, with unit tests, before any
  endpoint existed.

### 5. AI-written code was wrong: outbox retries (caught by a test)
- `unreachableRepairerEndsInFailedAndCanBeRetried` failed: the message was still `PENDING` after
  three dispatch runs. The log showed only two delivery attempts.
- Inferred cause: the Java clock is finer than the database's microseconds, so "retry now" could
  round up to just after the next poll.
- Fix: truncate the application clock to microseconds. The suite then passed five runs in a row.
- Lesson: the code compiled and read correctly; only running it showed the fault.

### 6. Design gap found while building the UI
- The design had both 30-second background refetching and `expectedVersion`. Together, a refetch
  during typing would update the version and let the adjuster overwrite a change they never saw.
- Change: forms keep the version seen when typing began and ask for confirmation if it moves.
  Covered by a component test. The server check alone would not have caught this.

### 7. Verification
- Fresh clone: backend package and tests, `npm ci`, both apps started, smoke test of payment,
  close refusal, upload, oversized upload, message success and failure, and screenshots.
- One smoke check printed an empty error message; rechecked with curl, the API was returning the
  correct 422. The fault was in the test script.

### Delivery pace
The AI produced design, code and tests far faster than the brief's 2 to 3 hour estimate; the commit
timestamps show this. Review of the result by the candidate is the remaining work.

### 8. Candidate direction: restructure the backend
- The candidate reviewed the AI's flat feature packages and asked for package by feature with
  layers inside each feature, analysis first.
- Analysis found: a controller calling a repository, no adjuster feature, entities crossing
  features, nested request and response types, and nothing enforcing structure.
- Result: layered packages, `AdjusterService`, `ClaimMapper`, one file per DTO, and ArchUnit rules.
  No API or schema change. The existing 17 tests and 7 new rules pass.

### 9. Candidate-requested code review and fixes
- The candidate reported that writes gave no success feedback, and asked for a senior-level review
  with findings listed before any change. The AI reviewed code it had written itself and found
  further defects, including: a `requestId` that stayed stuck after a lost response, a payment
  retry check that ignored the reference, framework errors without a `code` (confirmed against the
  running app), and uploads that could be duplicated after a timeout.
- The candidate approved fixing items 1-7 and asked for a more responsive frontend.
- Fixed: success messages, duplicate-request recovery, reference check, error codes, idempotent
  upload with a longer timeout, confirmation before payment, rejection and closing, per-message
  error handling in the dispatcher. Added: search debounce and a phone layout.
- Items 8-10 (gateway timeout, uploads on closed claims, wider frontend tests) remain open.
- A headless screenshot showed the app stuck on "Loading". Driving the browser over DevTools
  showed the app was fine and the capture method was at fault.

### 10. Candidate direction: fault tolerance and connection pooling
- The candidate asked for fault tolerance on external calls, connection pooling (noting the H2
  database) and closure of the open review comment about the gateway timeout.
- AI pointed out that HikariCP was already pooling H2 by default, so the work was explicit limits.
- Added Resilience4j time limit and circuit breaker, a bounded call pool, database timeouts, a 503
  response, and a simulated hanging partner. The only external call is still simulated.

### 11. Candidate direction: close the remaining review comments
- Uploads on closed claims: the AI applied the rule messaging already had (no additions once
  `CLOSED`). This is a business assumption for the candidate to confirm.
- Added screen-level tests for messages, documents and the caseload.

### 12. Candidate direction: login and authentication
- The candidate asked for Spring Security although the brief does not require it, overriding the
  earlier AI proposal to leave it as a documented gap.
- Added session login, CSRF protection, BCrypt, a sign-in page and expiry handling. The trusted
  `X-Adjuster-Id` header was removed; the actor now comes from the session.
- Authorisation is deliberately not included.

### 13. Candidate direction: standard service and entity layout
- The candidate supplied a target layout (controller, service with `Impl`, repository, entity, dto
  with request and response types, mapper) and asked for the project to follow it.
- Applied to all features, not only `claim`: `domain` renamed to `entity`, each service split into an
  interface and `Impl`, DTOs renamed to `*Request` and `*Response`, mappers added for documents and
  messages, and an ArchUnit rule so that callers depend on interfaces. API JSON is unchanged.
- Unlike the example, one request type per operation was kept: status, reserve and payment accept
  different fields, so a single `ClaimRequest` would weaken validation.
- The AI's first rename also rewrote Spring's `data.domain` imports; the compiler caught it.

## Candidate review and overrides
_To be written by the candidate, in their own words: what you checked, what you disagreed with,
what you changed and why, and what you think AI did to the quality of this work._
