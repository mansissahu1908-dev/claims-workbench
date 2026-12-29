# AI Working Journal

**AI Assistant:** Claude Code  
**Project:** Claims Workbench  
**Backend:** Java 17, Spring Boot, Maven  
**Frontend:** React, TypeScript, Vite  
**Database:** H2 with Flyway migrations

This journal records the development process, architectural decisions, AI recommendations, candidate directions, implementation reviews, defects identified, and verification performed.

The purpose is to document how AI was used as an engineering assistant while retaining candidate ownership of technical decisions and final validation.

---

## 1. Initial Direction Provided by the Candidate

The initial directions given to the AI assistant were:

1. Summarise and interpret the assessment brief.
   2. Use Java 17 and Spring Boot for the backend and React for the frontend.
   3. Document the architecture, requirements, data model, and API contract before implementation.
   4. Establish a clear project structure.
   5. Maintain a meaningful Git development history.

Environment setup and work on the assessment deliverables followed as later project activities; they are described in the entries below.

## 2. Assessment Brief Analysis

The AI assistant analysed the assessment brief and highlighted the expected functionality, domain requirements, and potential implementation challenges.

One ambiguity in the brief was that it referred to backend development being handled by a separate team while also expecting a working application. The candidate chose to build both the backend and frontend so the complete application workflow could be implemented and demonstrated.

The assessment also contained a placeholder for the hiring panel's submission contact. It had no relationship to the repairer messaging design or the application architecture.

## 3. Development Environment Setup

The AI assistant identified the required development tools and helped establish the local environment.

The following tools were installed or configured:

- Git for version control.
  - Eclipse Temurin Java 17.
  - Node.js LTS and npm.
  - Apache Maven, with the downloaded distribution checksum verified.
  - Maven Wrapper for reproducible project builds.

Git author details were configured for the project.

Project directory:

`C:\Users\sahum\claims-workbench`

The candidate used the locally installed tools to build, run, and verify the application.

## 4. Initial Architecture and Design Proposals

The AI assistant proposed an initial architecture and documented the main requirements, domain model, API contract, and implementation approach.

The candidate selected Java 17 and Spring Boot for the backend and React for the frontend. TypeScript was an AI proposal.

The proposed frontend tooling included Vite and TypeScript.

The initial architecture considered:

- Claims and adjuster management.
  - Claim lifecycle and status transitions.
  - Financial operations, including reserves and payments.
  - Claim documents.
  - Repairer communication.
  - Audit history.
  - Concurrency handling.
  - Reliable external communication.
  - Error handling and validation.

The candidate reviewed the proposed direction and allowed implementation to proceed while retaining the option to revisit decisions during subsequent code reviews.

## 5. Design Review and Implementation Approach

The initial design was not subjected to a formal, exhaustive review before implementation began.

The candidate asked the AI assistant to proceed with the proposed architecture and establish a working implementation first.

A more detailed engineering review was performed after the initial working version became available.

This review focused on:

- Separation of responsibilities.
  - Domain invariants.
  - Transaction boundaries.
  - Concurrency and stale updates.
  - Security and authorization.
  - Error handling.
  - Reliability of external communication.
  - Test quality.
  - Frontend and backend consistency.

The candidate requested targeted improvements when the initial implementation did not sufficiently address these concerns.

## 6. Architecture Decisions and Trade-offs

The following decisions were made during the project.

| Area | Decision | Reasoning | Origin |
|---|---|---|---|
| Application architecture | Modular monolith | Keeps deployment and development simple while maintaining clear domain boundaries. | AI proposal; approved later (22.2) |
| Backend | Java 17 and Spring Boot | Provides a mature ecosystem and strong support for transactional business applications. | Candidate-requested (Java 17, Spring Boot) |
| Frontend | React and TypeScript | Provides component-based development and compile-time type checking. | React: candidate-requested. TypeScript: AI proposal; accepted, not individually approved (22.2) |
| Database | H2 with Flyway | Keeps local setup lightweight and supports repeatable schema migrations. | AI proposal; approved later (22.2) |
| Concurrency | Optimistic locking | Prevents silent overwrites when multiple adjusters update the same claim. | AI proposal; approved later (22.2) |
| Payment processing | Idempotency | Prevents duplicate financial operations during retries. | AI proposal |
| Audit history | Transactional audit records | Keeps important business changes traceable. | AI proposal; accepted, not individually approved (22.2) |
| Repairer communication | Transactional outbox | Separates business transactions from external message delivery. | AI proposal; approved later (22.2) |
| API errors | Consistent structured error responses | Makes errors predictable for frontend handling and debugging. | AI proposal; accepted, not individually approved (22.2) |
| Frontend concurrency | Preserve the version observed when editing begins | Prevents background refetches from silently changing the version used for an update. | AI finding and fix |
| Package structure | Package by feature | Keeps related domain logic together and improves maintainability. | Candidate-requested |
| Architecture validation | ArchUnit | Helps enforce architectural boundaries through automated tests. | AI proposal during the candidate-requested restructure |
| Database connections | Bounded HikariCP pool | Avoids unbounded database connection consumption. | Candidate-requested |
| Authentication | Spring Security session authentication | Establishes a server-verified user identity. | Candidate-requested |
| Authorization | Claim-level ownership | Prevents an adjuster from accessing another adjuster's claims. | Candidate-directed override of the AI proposal (21) |

These decisions were made with the assessment's time and complexity constraints in mind.

The design did not introduce a distributed microservice architecture, Kafka, Redis, Elasticsearch, or other infrastructure that was not necessary to demonstrate the required functionality.

## 7. Initial Project Baseline

The initial implementation baseline consisted of:

**Backend**
- Java 17.
  - Spring Boot 3.5.
  - Maven Wrapper.
  - H2 database.
  - Flyway database migrations.
  - Modular monolith architecture.

**Frontend**
- React.
  - TypeScript.
  - Vite.

**Initial reliability decisions**
- Optimistic locking.
  - Transactional audit records.
  - Outbox-based communication.
  - Local document storage.
  - Standardised API error handling.

Authentication was not part of the initial baseline. It was introduced later as an additional security improvement.

The implementation started with a lightweight local development setup.

## 8. Claim Lifecycle and Domain Invariants

The AI assistant implemented the initial claim lifecycle and financial domain logic.

The AI assistant placed the important business rules in the domain layer rather than relying entirely on controller validation or frontend restrictions.

The claim domain included lifecycle rules and financial constraints.

The implementation covered:

- Valid claim status transitions.
  - Restrictions on invalid lifecycle changes.
  - Required reasons for selected transitions.
  - Financial validations.
  - Reserve and payment consistency.
  - Restrictions on closing claims with outstanding financial obligations.
  - Auditability of important changes.

The AI assistant added unit tests around the domain rules before expanding the API implementation.

This approach helped establish the business invariants independently of the HTTP layer.

## 9. Outbox Retry Timestamp Precision Defect

During testing, an issue was identified in the outbox retry scheduling behavior.

The application used Java time values, while the database stored timestamps with lower precision. This created a mismatch when comparing retry timestamps.

The issue could cause a message to become eligible for retry at a slightly different time than expected.

The AI assistant identified the defect from a failing test and normalised the timestamp precision.

The implementation truncated the relevant clock value to the precision supported by the database.

The AI then ran the test suite five consecutive times, and it passed each time.

**Learning:** Timestamp precision is an integration concern between application code and database storage. Time-dependent tests should account for the precision of the persistence layer.

## 10. Frontend Stale-Version Handling

While building the frontend, the AI assistant identified a concurrency issue.

The application used optimistic locking on the backend. However, frontend background refetching could replace the claim version currently held by an adjuster while the adjuster was editing a form.

This meant that the frontend could unintentionally submit a newer version than the one the adjuster had originally viewed.

Backend optimistic locking alone was insufficient if the frontend did not preserve the version associated with the user's editing session. The AI assistant implemented a fix without being asked.

The resulting approach preserved the version observed when editing began and handled situations where the server-side version had changed.

The UI could then inform the adjuster about the concurrent change instead of silently overwriting the original version context.

A component-level test was added for this behavior.

**Learning:** Concurrency correctness must be considered across the complete request lifecycle, including frontend state management and backend persistence.

## 11. Fresh-Clone and Application Verification

The AI assistant verified the project from a clean setup rather than relying only on an already-running local environment.

The verification process included:

1. Checking out the project.
   2. Building the backend.
   3. Running backend tests.
   4. Installing frontend dependencies using `npm ci`.
   5. Building the frontend.
   6. Starting the backend and frontend.
   7. Exercising representative API workflows.
   8. Checking expected validation and error responses.

During smoke testing, one script returned an empty error message.

The AI assistant did not treat this as an application failure straight away. It investigated the behavior using a direct HTTP request.

The request returned the expected validation response, with HTTP 422.

This established that the script's handling of the response was the issue rather than the application returning an unexpected result.

**Learning:** Verification tools and scripts can themselves have defects. A failed script should be investigated independently before concluding that the application is broken.

## 12. Package-by-Feature Refactoring and Architecture Boundaries

The candidate requested a package-by-feature structure to improve maintainability and domain separation.

The AI assistant helped reorganise the backend and introduce clearer boundaries.

The changes included:

- Separating claim-related functionality.
  - Introducing an `AdjusterService`.
  - Introducing a `ClaimMapper`.
  - Separating DTOs from persistence entities.
  - Introducing service interfaces where appropriate.
  - Adding ArchUnit tests for architectural rules.

The AI assistant compiled the new structure and ran the tests.

During this work, an accidental change to Spring Data domain imports caused compilation problems. These were investigated and corrected.

The updated implementation passed the then-current test suite, including the architecture rules.

**Learning:** Refactoring should preserve framework contracts and existing behavior. A structurally cleaner design is not useful if it introduces accidental compilation or runtime regressions.

## 13. Senior-Level Code Review and Correctness Improvements

The candidate requested a deeper review of the working implementation, with emphasis on how the application would behave under real operational conditions.

The review identified several areas requiring attention.

The candidate reviewed the findings and approved targeted improvements, including:

1. Improving recovery when a client loses the response to a successful request.
   2. Refusing a repeated payment request ID that arrives with a different payment reference.
   3. Providing consistent error codes.
   4. Handling duplicate document uploads safely.
   5. Improving user-facing success and error messages.
   6. Improving outbox dispatcher error handling.
   7. Improving frontend search debounce behavior.
   8. Improving responsive layout behavior.
   9. Adding appropriate confirmations for important operations.

The findings came from the AI assistant's review. The candidate reviewed them and approved the fixes.

**Evidence checked on 29 December 2026:** code for all nine items is present. Items 1 to 7 and 9 have automated tests for their main behavior. Item 8, the responsive layout, consists of CSS media queries and has no automated test.

**Learning:** A successful implementation should account for failures that occur after the server has processed a request but before the client receives its response.

## 14. Fault Tolerance and Resource Management

The candidate requested improvements to resource management and external integration failure handling.

The AI assistant helped introduce or configure:

- Bounded database connection pooling through HikariCP.
  - Database connection and query timeouts.
  - A bounded execution pool for external operations.
  - Resilience4j time limiter and circuit breaker configuration.
  - Controlled handling of slow or unavailable external services.
  - Appropriate service-unavailable responses.

A simulated slow or hanging external partner was used to examine the behavior of the integration boundary.

The intention was to prevent a slow external dependency from consuming application resources indefinitely.

The implementation was kept proportionate to the assignment, without introducing a larger distributed infrastructure.

**Learning:** Reliability is not only about retrying failed operations. It also requires resource limits, timeouts, and a controlled response when dependencies become unavailable.

## 15. Closed-Claim Document Restrictions

The AI assistant's code review identified that document uploads should be restricted on closed claims, and left it as an open review comment.

Allowing unrestricted document uploads after a claim had been closed could create inconsistent business behavior.

The candidate asked for the outstanding review comments to be closed. The AI assistant applied the existing messaging restriction to document uploads and updated the tests. The change was recorded at the time as an implementation assumption requiring candidate confirmation.

**Confirmation during the current review:** the candidate has now confirmed that blocking document uploads on closed claims is an approved business rule. This is a later confirmation, not a decision made by the candidate during implementation.

The restriction was intended to be enforced server-side rather than relying only on disabling frontend controls.

**Learning:** Business restrictions must be enforced at the backend boundary because clients cannot be trusted to enforce domain rules.

## 16. Authentication and Session Security

The candidate requested an additional authentication layer even though a complete identity and access-management system was not part of the original assessment requirements.

The AI assistant helped introduce Spring Security with:

- Session-based authentication.
  - Login functionality.
  - BCrypt password hashing.
  - CSRF protection.
  - Session expiration.
  - Authenticated user identity.
  - Removal of reliance on the client-supplied `X-Adjuster-Id` header.

The candidate explicitly decided not to introduce a full role-based access-control model.

However, authentication and authorization were treated as separate concerns.

Role-based access control (RBAC) was excluded from the initial implementation because it was outside the assignment's scope. Claim-level ownership authorization was subsequently introduced, as documented in Entry 21, to ensure that authenticated adjusters could access only their assigned claims.

**Learning:** Authentication establishes who the user is; authorization determines what that user is permitted to access.

## 17. Service Layer and Persistence Structure Improvements

The candidate requested additional separation between controllers, business logic, persistence entities, and API contracts.

The AI assistant helped introduce or refine:

- Service interfaces and implementations.
  - Entity packages.
  - Request and response DTOs.
  - Mapper classes.
  - Feature-oriented package organisation.
  - ArchUnit rules.

The purpose was to keep controllers focused on HTTP concerns and avoid exposing persistence entities directly through API responses.

During this refactoring, compilation identified accidental changes to Spring Data imports. The issue was corrected and the build was rerun.

The package structure was retained after the build and tests passed.

## 18. Additional Design and Correctness Gaps Identified

The candidate asked the AI assistant to cross-check the documented design decisions against the implementation. This review exposed several gaps and edge cases requiring attention:

- Stale status updates.
  - Duplicate payment requests after a lost response.
  - Duplicate message creation after a lost response.
  - Document and message operations racing with claim closure.
  - Frontend forms remaining available when the backend refuses an operation.
  - Inconsistent recovery behavior following partial or uncertain requests.

The review highlighted that individual endpoint correctness does not automatically guarantee correctness under concurrent operations.

The candidate reviewed these findings and approved fixing them.

The relevant changes were implemented and tested as part of the subsequent verification work.

## 19. Test Package Reorganisation

The candidate requested that tests follow the application's package-by-feature structure.

The existing test suite was reorganised to make test ownership and responsibilities clearer.

The resulting structure included:

- Shared API test support.
  - Architecture tests.
  - Claim API tests.
  - Claim lifecycle tests.
  - Closing race tests.
  - Document API tests.
  - Message API tests.
  - Security tests.
  - Infrastructure and connection-pool tests.

The document and message API tests were separated instead of keeping unrelated test scenarios in a single large test class.

A clean build was run to avoid relying on stale compiled classes.

At the time of this reorganisation, the test suite contained 41 backend tests with no failures.

No intended business-method behavior was changed merely for the purpose of reorganising the test classes.

## 20. Test Quality, Coverage, and Test Data Improvements

The candidate requested a deeper review of the test suite, not just an increase in the number of tests.

The review considered whether tests genuinely exercised the intended behavior and whether important failure paths were covered.

### 20.1 Additional scenarios requested

The candidate asked the AI assistant to investigate and test:

- Database rollback after partial writes.
  - Overlapping payment operations.
  - Upload size boundaries.
  - Document storage key behavior.
  - Message redelivery.
  - Duplicate message processing.
  - Pagination behavior.
  - Invalid identifiers.
  - Payment amount validation.
  - Session identifier changes.

### 20.2 Defective rollback test

One rollback test initially appeared to verify transactional behavior but was ineffective because the repository interface was mocked using `callRealMethod`.

The AI assistant identified the ineffective rollback test through a mutation-testing exercise. It deliberately introduced a defect in a scratch copy and checked whether the test suite detected it. The rollback test continued to pass, exposing that it was not exercising the intended transactional behavior. The AI assistant then corrected the test setup.

**Learning:** A passing test is meaningful only if it fails when the behavior it is intended to protect is broken.

### 20.3 Coverage snapshot

A test coverage snapshot at that stage reported approximately:

- 93% line coverage.
  - 75% branch coverage.

The claim entity's branch coverage was reported at approximately 93%.

These figures were recorded as a snapshot, not as a guarantee of the final coverage after subsequent changes.

### 20.4 Test data improvements

The candidate requested improvements to reduce reliance on hardcoded database IDs and user identifiers.

The AI assistant introduced a `TestData` approach to create records dynamically and return their generated IDs.

Ordinary API tests were adjusted to use the application principal where appropriate.

Security and upload tests continued to use actual login behavior where that was important to the scenario.

The intention was to make tests independent of fixed database sequences and seeded records.

### 20.5 Further test review

The candidate and AI assistant reviewed additional weaknesses, including:

- A weak sorting test.
  - Partial-name matching in search.
  - Seeded login behavior.
  - Repeated test-user creation during upload tests.
  - Pagination and malformed identifier handling.
  - Payment validation.
  - Session identifier regeneration.

The review identified that partial-name matching was not adequately tested. The candidate requested additional tests to improve confidence in search behavior.

The candidate requested corrections where tests were not proving the intended behavior.

A mutation check was also performed for sorting behavior. Disabling the relevant sorting behavior caused the corresponding test to fail, providing additional evidence that the test was meaningful.

### 20.6 Verification status

After these improvements, the backend suite was reported to contain 62 tests passing.

This count was later increased during the ownership authorization work documented in Entry 21.

## 21. Claim-Level Ownership Authorization

**Candidate-directed override of the AI's initial recommendation:**

> The AI initially suggested allowing every authenticated adjuster to view all claims while restricting modifications to the assigned adjuster. I rejected this approach because read access would still expose sensitive claimant and financial information. I chose strict ownership instead: an adjuster should only be able to access claims assigned to them. This restriction should be enforced by the backend, not merely through frontend filtering.

During the security review, the candidate considered whether every authenticated adjuster should be allowed to view all claims or only claims assigned to them.

The candidate chose strict claim ownership.

The reasoning was that authentication alone should not imply unrestricted access to all claims. Even without a supervisor role, an adjuster should not automatically be able to access another adjuster's claim data.

### 21.1 Authorization decision

The selected rule was:

- An adjuster can access claims assigned to them.
  - An adjuster cannot access claims assigned to another adjuster.
  - Requests for claims outside the user's ownership return 404 to avoid revealing whether another adjuster's claim exists.
  - The frontend does not determine authorization.
  - The backend derives the adjuster identity from the authenticated principal.
  - Client-supplied adjuster IDs cannot be used to impersonate another adjuster.
  - The Everyone caseload option was removed because no supervisor permission model existed.

### 21.2 Enforcement approach

The candidate's decision was strict ownership (see the override above). The AI assistant designed and implemented a reusable ownership check in the backend service layer.

The candidate's requirement was that authorization cover claim operations and their nested resources, not only the main claim retrieval endpoint:

- Claim retrieval and updates.
  - Claim listing and filtering.
  - Financial operations.
  - Document operations.
  - Repairer message operations.
  - Nested resources associated with a claim.

The backend checks ownership of the claim and, for a document or message requested by its own ID, ownership of the claim it belongs to. This was confirmed against the code and ownership tests for the current claim endpoints. A new endpoint has to call the same check.

The candidate also requested that the authenticated principal remain the source of the adjuster identity rather than trusting an identifier supplied by the frontend.

### 21.3 Frontend behavior

The frontend was updated to remove the Everyone option and client-supplied assignee filtering.

When an access request returned 404, previously cached claim data was not to be treated as permission to continue displaying the claim. The claim page implements this, but no frontend test covers it and it has not been checked in a browser.

### 21.4 Testing and verification

The candidate requested tests for ownership restrictions and cross-adjuster access.

The AI assistant also performed checks in a throwaway test setup where relevant ownership behavior was disabled, to examine whether the tests detected the missing restriction.

Live requests against a throwaway server using the seeded adjuster accounts were reported to behave as expected.

The resulting clean build was reported as:

- 70 backend tests passing.
  - 23 frontend tests passing.
  - Frontend production build passing.

On 29 December 2026 the ownership checks were deliberately disabled one at a time in a scratch copy. The ownership tests failed each time: for the claim lookup, for the by-ID document and message check, and for the caseload list filter. This shows the tests detect removal of those checks. It does not show that no other access path exists. The live requests were not repeated.

On 29 December 2026, after the ownership changes, the candidate validated the application manually in the browser and reported that it was working correctly.

**Learning:** Authorization must be enforced consistently across every route and nested resource. Hiding data in the UI is not an adequate security boundary.

## 22. Final Candidate Review, AI Collaboration, and Reflection

### 22.1 Review of AI recommendations

The candidate reviewed the AI-generated architecture, implementation suggestions, code changes, and test recommendations throughout the assignment.

The candidate used AI to accelerate implementation and explore possible solutions, but did not treat AI output as automatically correct.

Where issues were identified, the candidate asked for explanations and further verification, and directed improvements to package structure, concurrency, testing, security and claim ownership. Defects the AI assistant identified on its own are attributed to it in the entries above.

### 22.2 Decisions approved by the candidate

**Chosen or directed by the candidate:**

- Java 17, Spring Boot and React.
  - Session-based authentication.
  - Claim-level ownership authorization (a candidate-directed override, see Entry 21).
  - Bounded resource usage and controlled external integration behavior.

**AI proposals the candidate later approved:**

- Modular monolith rather than multiple microservices.
  - H2 with Flyway for the assessment environment.
  - Optimistic locking for concurrent updates.
  - Transactional outbox for reliable communication.

**AI proposals the candidate accepted without approving each one individually:**

- TypeScript.
  - Transactional audit records.
  - Structured API errors.

These decisions were selected based on the assignment's scope, time constraints, maintainability, and expected demonstration requirements.

### 22.3 Changes directed by the candidate

The candidate explicitly requested:

- Package-by-feature organisation.
  - Better separation between controllers, services, entities, DTOs, and mappers.
  - Bounded external calls, connection-pool limits and better resource management.
  - Authentication and claim ownership restrictions.
  - More meaningful tests, including rollback and concurrency cases.
  - Dynamic test data instead of hardcoded identifiers.
  - Success feedback and a more responsive frontend.
  - A manual testing guide.

The candidate approved fixes for issues the AI assistant identified, including retry and idempotency behavior, stale status updates and the claim-closing race. ArchUnit rules were proposed by the AI assistant during the restructure.

### 22.4 Defects and design issues reviewed

The following issues arose during the project:

1. Outbox timestamp precision mismatch.
   2. Frontend background refetch replacing the version observed when editing began.
   3. Payment retry and duplicate-processing scenarios.
   4. Duplicate document upload recovery.
   5. Stale claim status updates.
   6. Lost-response behavior.
   7. Inadequate rollback test setup.
   8. Missing or weak test coverage for important edge cases.
   9. Claim ownership and nested-resource authorization.
   10. The need to verify application behavior independently of test results.

Items 1, 2 and 7 were found and fixed by the AI assistant without candidate direction. For other items, the candidate reviewed findings, directed changes or requested verification. The candidate does not claim independent discovery or implementation of every issue.

### 22.5 Use of AI

AI was used for:

- Assessment brief analysis.
  - Architecture proposals.
  - Design and API documentation.
  - Code generation and refactoring.
  - Test generation.
  - Debugging and defect investigation.
  - Reviewing concurrency and transaction behavior.
  - Improving error handling and reliability.
  - Reviewing security and authorization.
  - Explaining technical trade-offs.

The candidate remained responsible for selecting the technology stack, approving design decisions, directing changes, reviewing implementation behavior, and deciding what was appropriate for the assessment.

### 22.6 Personal Reflection

Working on this assignment reinforced that using AI effectively in software engineering requires more than writing prompts and accepting generated code. AI was useful for accelerating implementation, exploring design alternatives, generating test cases, and identifying potential issues. However, the responsibility for understanding the system, evaluating trade-offs, and validating the final implementation remained mine.

One important learning was that passing tests does not automatically guarantee correctness. During the development process, some tests initially appeared to validate a scenario but were not actually exercising the intended behavior. For example, a rollback test was initially ineffective because of how a repository interface was mocked. This highlighted the importance of reviewing the tests themselves, understanding what they prove, and validating critical behavior independently rather than relying only on a green test report.

I also learned that correctness must be considered across the entire application workflow, not just within individual backend methods. The stale-version issue demonstrated this clearly: backend optimistic locking alone was insufficient when frontend background refetching could replace the version originally observed by the adjuster. The solution required preserving the version associated with the user's editing session and explicitly handling concurrent changes. This reinforced the importance of considering frontend and backend behavior together when designing reliable applications.

Another important consideration was choosing an appropriate level of complexity. The AI proposed a modular monolith rather than multiple microservices, along with an outbox pattern for reliable message dispatch. I reviewed and approved these approaches because they provided separation of responsibilities and reliability guarantees while keeping the application manageable within the assignment's scope. I also recognise that the selected H2 database and local integrations are suitable for demonstrating the workflow, but would need to be replaced or extended for a production deployment.

The introduction of claim-level ownership authorization was another example of evolving the design as the security requirements became clearer. Although role-based access control was outside the scope, allowing every authenticated adjuster to access every claim would have been an inappropriate assumption. Enforcing ownership at the backend service layer provided a more meaningful security boundary than relying on frontend filtering.

If I were to take this application further, my priorities would be:

- Replace H2 with PostgreSQL and validate database-specific behavior, migrations, indexes, and concurrency under realistic workloads.
  - Introduce stronger production security controls, including login rate limiting, account lockout, secure deployment configuration, and appropriate authorization capabilities for supervisory workflows.
  - Replace simulated repairer communication with a real integration, including operational monitoring, alerting, and reconciliation of failed or delayed messages.
  - Add deployment automation, centralized observability, database backups, and recovery procedures.
  - Perform broader end-to-end and load testing against realistic claim volumes and concurrent adjuster activity.

Overall, the most valuable outcome was learning to treat AI as an engineering assistant rather than an authority. Its suggestions helped accelerate development, but the quality of the result depended on questioning assumptions, reviewing generated code, investigating unexpected behavior, and independently verifying important decisions.

---

## 23. Final Verification and Known Limitations

The latest verification results recorded during development were:

| Area | Reported result |
|---|---|
| Backend automated tests | 70 passing |
| Frontend automated tests | 23 passing |
| Frontend production build | Passing |
| Ownership checks | Tested using seeded adjuster accounts and throwaway server |
| Architecture tests | Included in backend test suite |
| Browser validation after ownership changes | Candidate reported it working (manual, 29 December 2026) |
| Production deployment | Not implemented |
| Real repairer integration | Not implemented |

These are development-time results and should be updated if a subsequent clean build produces different results.

The backend tests, frontend tests and production build were run again on 29 December 2026, on the code as it stood after the last test change, with the same results. The live requests were not repeated in that run. The manual browser validation was done separately by the candidate.

### Known limitations and future improvements

The following areas were identified as future production improvements rather than requirements for the current assessment implementation:

1. Replace H2 with PostgreSQL and validate production database behavior.
   2. Integrate with a real repairer communication provider.
   3. Introduce claim intake functionality if required by the wider business workflow.
   4. Add HTTPS and production deployment configuration.
   5. Introduce a supervisor permission model if cross-adjuster access and reassignment are required.
   6. Add login rate limiting and account lockout.
   7. Implement centralized monitoring, alerting, and operational dashboards.
   8. Configure database backups and recovery procedures.
   9. Perform realistic load, concurrency, and end-to-end testing.

The application was intentionally kept as a manageable modular monolith. These future improvements should be introduced based on actual operational requirements rather than added prematurely.

---

**End of AI Working Journal**
