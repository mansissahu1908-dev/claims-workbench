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

Formal candidate approval of the architectural decisions is still pending (entry 18).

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

## 18. Final candidate review and overrides

To be completed by the candidate.

Record in your own words:

- Which initial design recommendations you reviewed.
- Which architectural decisions you approved and why.
- Which AI recommendations you changed or rejected.
- Which implementation defects you personally investigated.
- Which fixes you approved.
- What you learned from the AI-assisted development process.
- What you would improve further if given more implementation time.
