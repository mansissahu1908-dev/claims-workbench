# AI Working Journal

**Assistant:** Claude Code

Entries record the development process, candidate directions, AI recommendations, decisions and verification.

## 1. Direction given by the candidate

1. Summarise the assessment brief.
2. Proceed with Java 17 + Spring Boot and React.
3. Document the architecture, requirements, data model and API contract before implementation.
4. Maintain a meaningful Git commit history.
5. Meet all assessment deliverables.
6. Use winget for tooling installation and configure the Git commit author.

## 2. Reading the assessment brief

- AI identified a contradiction: "backend is being built by a separate team" versus "build both".
- Recorded this as assumption A1.
- AI identified that the submission contact was still a placeholder.

## 3. Environment setup

- Git, Java, Maven and Node were initially unavailable.
- Installed Git, Temurin 17 and Node LTS using winget.
- Maven was unavailable through winget, so it was downloaded from Apache.
- Verified the Maven download using its SHA-512 checksum.
- Configured Git commit author details as directed by the candidate.

## 4. Initial design proposals

AI proposed the initial requirements, scope, data model, API contract, architecture and architectural decision records (ADRs).

The candidate selected the technology stack:
- Java 17
- Spring Boot
- React

TypeScript, Vite and the remaining architectural decisions were AI proposals pending candidate review.

## 5. Design and architecture review

The design was **not** formally reviewed before implementation. The candidate asked for the build to proceed on the AI's proposals.

The deeper review happened after the first working version: the candidate asked for a senior-level (SDE III) code review of frontend and backend, with findings listed before any change (entry 13). Further improvements followed as separate candidate requests (entries 12 and 14 to 17).

## 6. Design decisions and where they came from

| Area | Decision | Reason | Origin |
|---|---|---|---|
| Architecture | Modular monolith | Avoid unnecessary distributed complexity | Initial AI proposal |
| Database | Optimistic locking with a version field | Prevent silent overwrites | Initial AI proposal |
| Payments | Request-level idempotency | Protect against duplicate retries | Initial AI proposal; retry check fixed after review |
| Audit | Persist business events transactionally | Consistent claim history | Initial AI proposal |
| Messaging | Transactional outbox | Do not lose messages between database update and delivery | Initial AI proposal |
| API | Standard error and idempotency behaviour | Consistency and retry safety | Initial AI proposal; gaps fixed after review |
| Frontend | Preserve the version seen when editing begins | Background refresh must not change the editing context | Found by AI while building the UI |
| Package structure | Package by feature, layers inside each | Cohesion and ownership | Candidate request |
| Architecture tests | ArchUnit dependency rules | Prevent accidental violations | Added with the candidate's restructure |
| Reliability | Bounded external calls and circuit breaker | A hanging partner must not consume resources | Candidate request |
| Database connections | Explicit HikariCP limits | Control connection usage | Candidate request |
| Authentication | Session-based login with CSRF protection | Trusted actor identity | Candidate request, added late |

## 7. Approval status

The implementation baseline was recorded in:

- `docs/01-requirements.md`
- `docs/02-architecture.md`
- `docs/03-data-model.md`
- `docs/04-decisions.md`
- `docs/api-contract.md`

The initial baseline was Java 17 and Spring Boot 3.5, React with TypeScript and Vite, a modular monolith, H2 with Flyway, optimistic locking, a transactional outbox and local filesystem document storage. It had no authentication; session-based authentication and CSRF protection were added later (entry 16).

Formal candidate approval of the architectural decisions is still pending (entry 22).

## 8. Implementation: backend domain and API

- Lifecycle and financial rules were implemented in the `Claim` entity first.
- Unit tests were added before endpoint development.
- Backend implementation proceeded feature by feature.

## 9. AI-written code defect: outbox retries

- Test `unreachableRepairerEndsInFailedAndCanBeRetried` failed.
- The message remained PENDING after three dispatch runs.
- Logs showed only two delivery attempts.
- The inferred cause was a precision difference between the Java clock and database microsecond timestamp precision.
- Fix: truncate the application clock to microseconds.
- The test suite passed five consecutive runs after the correction.

**Lesson:** Code that compiles and appears correct can still contain timing defects. Executable tests exposed the issue.

## 10. Design gap discovered during frontend development

- The design included both 30-second background refetching and `expectedVersion`.
- A refetch during editing could replace the version the adjuster originally saw.
- This could allow the user to overwrite changes without understanding that the underlying claim had changed.
- The AI changed the forms to preserve the version from when editing began and to ask for confirmation if the server version changes.
- A component test was added.

**Lesson:** Backend optimistic locking alone does not guarantee a safe user editing experience.

## 11. Verification

- Performed a fresh-clone verification.
- Ran backend package and tests.
- Ran `npm ci`.
- Started both applications.
- Executed smoke tests for:
  - Payment.
  - Claim closing refusal.
  - Document upload.
  - Oversized upload.
  - Message success.
  - Message failure.
- Captured screenshots.

One smoke test printed an empty error message. A subsequent curl request confirmed the API returned the expected 422 response. The issue was in the smoke-test script rather than the application.

## 12. Candidate-requested backend restructuring

The candidate reviewed the initial backend structure and requested package-by-feature organisation with layers inside each feature.

The initial review identified:

- A controller calling a repository directly.
- No dedicated adjuster feature.
- Entities crossing feature boundaries.
- Nested request and response types.
- No architectural enforcement.

Changes made:

- Introduced layered packages.
- Added `AdjusterService`.
- Added `ClaimMapper`.
- Separated DTOs into individual files.
- Added ArchUnit rules.

No API or database schema changes were made.

The existing 17 tests and seven new architectural rules passed.

## 13. Candidate-requested code review and fixes

The candidate reported that write operations lacked success feedback and requested a senior-level code review before making changes.

The AI reviewed the implementation and identified additional defects, including:

- A request ID remaining stuck after a lost response.
- Payment retry validation ignoring the reference.
- Framework-generated errors without an application error code.
- Document uploads potentially being duplicated after a timeout.

The candidate approved fixing findings 1–7 and requested a more responsive frontend.

Changes made:

- Added success messages.
- Improved duplicate-request recovery.
- Added payment reference validation.
- Standardised error codes.
- Added idempotent upload handling with a longer timeout.
- Added confirmation before payment, rejection and closing.
- Added per-message error handling in the dispatcher.
- Added search debounce.
- Added a phone-responsive layout.

The following items were initially left open:

- Gateway timeout handling.
- Upload restrictions on CLOSED claims.
- Wider frontend tests.

## 14. Candidate-requested fault tolerance and connection pooling

The candidate requested improvements to external-call fault tolerance, database connection pooling and the outstanding gateway timeout review finding.

Changes made:

- Confirmed that HikariCP was already providing connection pooling for H2.
- Added explicit pool limits.
- Added Resilience4j time limiter and circuit breaker.
- Added a bounded call pool.
- Added database timeouts.
- Added a 503 response.
- Added a simulated hanging partner to exercise timeout behaviour.

The only external call remains simulated.

## 15. Candidate-requested closure of remaining review comments

The candidate requested closure of the outstanding review comments.

Changes made:

- Applied the existing messaging restriction to document uploads on CLOSED claims.
- Added screen-level tests for messages, documents and the caseload.

The CLOSED-claim document restriction was an implementation assumption and required candidate confirmation.

## 16. Candidate-requested authentication

The candidate requested Spring Security even though the assessment brief did not require authentication.

Changes made:

- Added session-based login.
- Added CSRF protection.
- Added BCrypt password hashing.
- Added a sign-in page.
- Added session expiry handling.
- Removed the trusted `X-Adjuster-Id` header.
- Actor identity now comes from the authenticated session.

Role-based authorisation was deliberately excluded.

## 17. Candidate-requested standard service and entity layout

The candidate supplied a target project structure:

- Controller.
- Service interface.
- Service implementation.
- Repository.
- Entity.
- DTO request and response.
- Mapper.

The candidate requested that all features follow this convention.

Changes made across all features:

- Renamed `domain` packages to `entity`.
- Split services into interfaces and implementations.
- Renamed DTOs to `*Request` and `*Response`.
- Added document and messaging mappers.
- Added an ArchUnit rule requiring callers to depend on service interfaces.

Separate request types were retained for individual operations because status, reserve and payment operations accept different fields. A single generic `ClaimRequest` would weaken validation.

During the initial rename, Spring's `data.domain` imports were also modified accidentally. Compilation caught the issue.

## 18. Gaps found while verifying the decision records

The candidate supplied 14 findings to check the decision records against the code, then approved
fixing the gaps the check exposed:

- Status actions lacked the stale-edit protection of the reserve and payment forms.
- A lost response followed by a reload could apply a payment or message twice.
- A document or message could be added while the claim was being closed.
- The reserve form was shown where the server refuses the change.
- The requirements and the README demo step did not match the behaviour.

The AI had written the affected code, and its earlier review had not caught these.

## 19. Candidate-requested test package restructuring

The candidate noticed that several test classes sat directly under `com.protectyou.claims` while the
production code was organised by feature. They asked for the tests to follow the same structure,
with a before and after proposal and no changes until they approved it.

The AI proposed, and the candidate approved:

- `ClaimApiTest` and `ClosingRaceTest` under `claim`; `ClaimRulesTest` stays in `claim.entity`.
- Splitting `DocumentAndMessageApiTest` into `document.DocumentApiTest` (4 tests) and
  `messaging.MessageApiTest` (2 tests), because the two groups cover separate features. The split
  was the AI's recommendation.
- `SecurityTest` under `common.security`, matching `SecurityConfig`; `ArchitectureTest` under
  `architecture`; `ConnectionPoolTest` under `infrastructure`.
- `ApiTestSupport` under a shared `support` package.

Test method bodies were not changed; only packages, imports and the class split. A clean build ran
41 backend tests with no failures, the same number as before.

A clean build matters after moving classes. Earlier, backend tests had failed because compiled
classes from the old `domain` packages were still in `target` after the rename to `entity`, so
Hibernate found two entities named `Adjuster`.

## 20. Candidate-directed testing improvements

### Gap tests

The candidate proposed eight further cases, listed what the suite already covered, and said not to
repeat it. The AI inspected the code first. Flyway on an empty database was already exercised by
every Spring test, so nothing was added for it. Tests were added for overlapping payments, rollback
after partial writes, both sides of the 10 MB limit (on a real server, because MockMvc skips the
container that enforces it), the generated storage key and redelivery of a sent message.

To check that the new tests could fail, the AI broke each protection in a scratch copy.

**AI-written test defect.** The first rollback test passed for the wrong reason. It called
`callRealMethod()` on a repository interface, which threw a `MockitoException` before anything was
flushed or checked. The request still returned 500, so the test stayed green. The broken-protection
check led the AI to this. The test now flushes for real and records what was written before
confirming that it is gone.

### Coverage

The candidate asked what coverage should be. The brief sets no figure. JaCoCo, run from the command
line, showed which rules were tested in one direction only, and the candidate asked for those tests.
At 56 tests it measured about 93% of lines and 75% of branches, and 93% of branches in the claim
entity package. It was not measured again after later tests.

### Test setup without fixed identities

The candidate asked to remove the hardcoded user and database IDs. `TestData` now creates the rows a
test needs and returns their IDs. Ordinary API tests sign in with the application's own principal;
security and upload tests still use the real login. With the seed data removed from a scratch copy,
only the test of the seeded demo password failed.

### Code review of the new setup

The candidate ran `/code-review` on the uncommitted tests. It found defects in AI-written test code:

- The caseload test stayed green if sorting was ignored, because the default order already matched.
  The AI had described the test as checking exact results.
- Search no longer checked partial matching.
- No test signed in as a seeded adjuster.
- The upload test created a new user for every method.

The candidate asked for all four to be fixed, and for small tests of paging, malformed IDs, payment
amounts and the session ID change at login. A clean build then ran 62 backend tests with no
failures. With sorting disabled in a scratch copy, the caseload test now fails.

### Still open

At this point any signed-in adjuster could read and change any claim. The AI suggested letting
everyone view but only the assigned adjuster change a claim. The candidate chose a stricter rule
(entry 21).

## 21. Candidate-specified claim ownership authorisation

The candidate wrote the policy and overrode the AI's suggestion: an adjuster may read and change
only the claims assigned to them, others are reported as not found, and no roles are introduced. The
"Everyone" option was to be removed or refused.

The AI implemented one ownership check used by the claim, document and message services, removed
the client-supplied `assigneeId` filter and the "Everyone" option, and added ownership tests. It
also stopped the claim page showing a cached copy after a "not found".

A clean build ran 70 backend tests with no failures, and the 23 frontend tests and build passed.
With the ownership check or the list filter disabled in a scratch copy, the new tests failed. Live
requests as two seeded adjusters against a throwaway server behaved as expected. The screens have
not been checked in a browser since this change.

## 22. Final candidate review and overrides

### 22.1 Review of the initial design

I understood and reviewed the initial design recommendations rather than treating them as decisions that should be accepted automatically. These included the modular-monolith architecture, H2 with Flyway, optimistic locking, request-level idempotency, transactional outbox messaging and local document storage. I considered how the proposals addressed the assessment workflow, data consistency and the limited time available for implementation. The initial implementation proceeded using the proposed direction, and I carried out a deeper review of the working implementation and its design during the later review and improvement steps recorded above.

### 22.2 Architectural decisions I approved

I approved the following decisions for the reasons described here:

- **Modular monolith:** The application supports one cohesive claims workflow and had a limited assessment timeline. A modular monolith avoided the additional operational and development complexity of multiple services, including inter-service communication, distributed transactions and separate deployment. Organising the code by feature still gives the business areas clear boundaries and leaves room to extract a module later if there is a real need.
- **Optimistic locking:** Multiple adjusters may work with the same claim. A version field allows the application to detect an update based on stale data and reject it instead of silently overwriting another adjuster's changes. This protects claim and financial information without requiring pessimistic locking for every update.
- **Transactional outbox:** Updating claim data and delivering a repairer message are separate operations. Persisting the message intent in the same database transaction as the business change prevents the application from losing the intent to send a message if the external delivery fails. A dispatcher can then retry delivery and record its outcome.
- **H2 with Flyway:** H2 file storage made the application easier to run locally for the assessment without requiring a separately installed database. Flyway still provides controlled, repeatable schema and demo-data migrations. PostgreSQL remains a sensible next step for production-oriented validation.
- **Spring Security authentication:** Although authentication was not required by the brief, I chose to add session-based authentication because claims contain claimant and financial information and changes should be attributable to an authenticated adjuster. Deriving the actor from the session is safer than trusting an adjuster ID supplied by the client. Role-based authorisation was left outside the implementation scope.

### 22.3 Changes I directed rather than accepting the initial implementation unchanged

I asked for several improvements after reviewing the implementation and its structure:

- I requested package-by-feature organisation, with controller, service, repository, entity, DTO and mapper responsibilities kept within the relevant feature. I also requested service interfaces and implementations across the features so callers depend on service contracts rather than concrete implementations.
- I requested ArchUnit rules to enforce architectural boundaries and catch unwanted dependencies through automated tests.
- I requested stronger external-call fault tolerance, including bounded calls, time limits and a circuit breaker, as well as explicit database connection-pool limits and database timeouts.
- I requested Spring Security with session-based login and CSRF protection, and removal of the trusted client-supplied `X-Adjuster-Id` header.
- I asked for a senior-level code review and for findings to be listed before changes were made. I then approved targeted fixes and usability improvements rather than asking for an unrestricted rewrite.

These were candidate-directed changes to the initial implementation. They are not recorded as wholesale rejection of the original architecture; they strengthened its structure, safety and operational behaviour.

### 22.4 Defects and risks I reviewed with AI assistance

Claude helped investigate and implement fixes for the following issues. My contribution was to review the findings, question the observed behaviour and verify the resulting changes through tests; I am not claiming that I independently discovered or implemented every defect and fix.

- **Outbox retry timestamp precision:** A retry test showed that a message remained `PENDING` after repeated dispatch runs, while logs showed fewer delivery attempts than expected. The investigation attributed this to a precision mismatch between the Java clock and the database timestamp. The application clock was truncated to microsecond precision, and the test suite passed five consecutive runs after the correction.
- **Stale data during frontend refresh:** Background refetching could replace the version associated with an adjuster's open edit form. That could undermine the purpose of backend optimistic locking by making the UI submit a newer version than the one the adjuster originally reviewed. The form was changed to preserve the version from the start of editing and to require confirmation if the server version changes.
- **Payment retry validation:** The review found that retry validation did not correctly account for the payment reference. This was corrected so a retry is checked against the relevant reference, helping prevent an unintended duplicate or incorrect payment operation.
- **Duplicate document uploads after timeout:** A timeout or lost response could leave the client unsure whether an upload had succeeded. Idempotent upload handling and duplicate-request recovery were added so retrying the same operation does not create another document within the supported idempotency scope.
- **Stale status updates:** Status actions did not initially have the same stale-edit protection as reserve and payment forms. This gap was identified during the decision-record verification and addressed so status changes are also protected against updates based on outdated claim information.
- **Lost responses and duplicate operations:** A payment or message could be applied again if the server completed the operation but the response was lost and the user retried after reloading. The implementation was strengthened with request-level idempotency and retry recovery to make these operations safer.

The review also considered related claim-closing races and UI inconsistencies recorded in entry 18, including attempts to add documents or messages while a claim was being closed and a reserve form being displayed when the server would reject the change. I approved addressing the gaps identified by that review.

### 22.5 What this review demonstrates about my use of AI

I used Claude as an implementation and investigation assistant, not as a substitute for engineering review. I supplied the technology direction and later specific structural, reliability, security and review requests. When issues appeared, I asked for the behaviour and findings to be examined, reviewed the proposed changes and used tests to check the resulting implementation. The review process also exposed issues that an earlier AI review had missed, which reinforced the need to validate generated code against the requirements and actual application behaviour.

### 22.6 Remaining reflection

I still need to add my personal reflection on the three most important lessons from this process and prioritise what I would improve with more implementation time. These should be completed in my own words before submission. The known gaps and possible next steps are documented elsewhere in the project and should be prioritised based on security, production readiness and the assessment's scope.
