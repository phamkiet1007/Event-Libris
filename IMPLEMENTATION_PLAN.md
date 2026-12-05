# Event-Libris - Implementation Plan

## 1. Purpose

Continue the existing Event-Libris project in `F:\Kiet\eventSourcing`, using
[`thanhmati/microservice-eventsourcing`](https://github.com/thanhmati/microservice-eventsourcing)
as an architectural and behavioral reference. Complete the missing application
flows, improve reliability and maintainability where appropriate, and keep this
document as the shared checklist for reviewing progress.

This is a staged implementation plan, not approval to replace the project
wholesale. Each phase should build on the current code and be verified before
moving to the next dependent phase.

## 2. Repository snapshot and constraints

### Event-Libris working copy

The local working copy currently contains:

- `bookservice`
- `commonservice`
- `discoveryserver`
- `employeeservice`
- `api-gateway`

All five services use Java 21 and Spring Boot 3.5.16 in their Maven
descriptors. The Book, Employee, and Discovery services use Spring Cloud
2025.0.3. The Gateway also uses Spring Cloud 2025.0.3. Each service has its
own Maven wrapper and test source tree. The root `README.md` documents local
configuration and test commands.

At the time this plan was written, the GitHub root listing for Event-Libris
showed `bookservice`, `commonservice`, and `discoveryserver`, but not
`employeeservice`, even though the local working copy contains that service.
The first phase must reconcile local files with the GitHub branch before any
implementation changes. Do not remove or overwrite local work to make the two
trees match.

### Reference project

The reference project contains Book, Employee, Borrowing, User, Notification,
Common, Discovery, and API Gateway services, with Docker Compose infrastructure
for Axon Server, Kafka/Zookeeper, Redis, and related tooling.

The reference repository currently has no `LICENSE` file at its root. Therefore
this plan does not authorize copying its source files verbatim. Use it to
understand features, architecture, API behavior, and integration expectations;
implement the required behavior in Event-Libris independently. If permission
or an applicable license is later established, record that decision before
changing this constraint.

## 3. Working principles

1. **Protect existing work:** inspect Git status and compare the local branch
   with the GitHub branch before editing. Preserve unrelated and uncommitted
   changes.
2. **Implement incrementally:** change one service or end-to-end capability at
   a time; avoid a wholesale import or rewrite.
3. **Verify before advancing:** run the smallest relevant build and tests after
   each phase. Record blockers and test outcomes below.
4. **Keep configuration safe:** do not commit tokens, passwords, private keys,
   or other secrets. Use environment variables or local-only configuration.
5. **Keep this plan current:** mark checklist items and status as work is
   completed, and record material scope or design decisions in the log.

## 4. Phases

### Phase 0 - Baseline and reconciliation

**Status:** Complete; baseline build failures recorded

- [x] Inspect the active branch, working tree status, and recent local changes.
- [x] Compare the local tree with the GitHub Event-Libris branch; explain the
      `employeeservice` difference and retain any local-only work.
- [x] Inventory each service's controllers, commands, aggregates, events,
      handlers, projections, configuration, and tests.
- [x] Compare the reference project by capability, not by copying files.
- [x] Run the existing Maven tests/build for each current service and record
      pre-existing failures separately from new regressions.
- [x] Create a feature-to-service map for the implementation phases.

**Exit criteria:** local-vs-remote differences are understood; baseline
failures and existing capabilities are recorded; no existing work has been
discarded.

**Baseline findings (2026-12-04):**

- Local branch is `main` at `4e8ae284a9c4154a8fd1e69a4f1f51f03dfaab36`,
  matching `origin/main` and the current GitHub `main` commit.
- The working tree was already non-clean before this phase. It includes a
  modified `bookservice/src/main/resources/application.properties`, an
  in-progress local `employeeservice` with staged and unstaged files, and an
  untracked `.idea/` directory. These were preserved. The plan and Copilot
  instructions were also untracked when added during this conversation.
- GitHub `main` contains `bookservice`, `commonservice`, and `discoveryserver`,
  but not `employeeservice`. Keep the local Employee service and its existing
  staged/unstaged changes; do not reconcile by deleting them.
- Local inventory: Book has command and query packages, a JPA projection,
  application configuration, and one context-load test; Common has shared
  exception advice/model and one context-load test; Discovery has Eureka server
  configuration and one context-load test; Employee currently has command
  handlers/events and one context-load test, with no query package present.
- Initial Book review found its create-aggregate constructor empty, while the
  command controller exposes create/update/delete and the aggregate only shows
  create handling. This is a Phase 1 follow-up, not changed in Phase 0.
- The root README remains a placeholder. The local root has no Gateway,
  Borrowing, User, Notification, or Compose infrastructure modules. These are
  mapped to later phases rather than copied wholesale from the reference.
- Maven tests were run sequentially with IntelliJ's bundled JDK 25.0.3 and an
  isolated Maven repository:

  | Service | Result |
  |---|---|
  | `commonservice` | Failed compilation: `ExceptionAdvice` calls a three-argument `ErrorMessage` constructor, but the model exposes only a no-argument constructor. |
  | `bookservice` | Could not resolve `com.sinzuki:commonservice:0.0.1-SNAPSHOT`; Common did not build/install. |
  | `discoveryserver` | Passed its existing context-load test. |
  | `employeeservice` | Could not resolve `com.sinzuki:commonservice:0.0.1-SNAPSHOT`; Common did not build/install. |

These are baseline results for the current working tree, which includes
pre-existing local changes. Phase 1 should address the Common compile issue and
then rerun dependent service tests; the existing tests are currently context
smoke tests rather than focused business-behavior coverage.

### Phase 1 - Foundations and existing services

**Status:** Complete

- [x] Review the Maven setup and dependency compatibility across all existing
      services.
- [x] Decide whether Spring Boot versions should be aligned; make that change
      only after checking Spring Cloud, Axon, and library compatibility.
- [x] Review `commonservice` responsibilities and avoid coupling domain
      services to unrelated shared implementation details.
- [x] Review service configuration and make deployment-specific values
      configurable without embedding credentials.
- [x] Complete and test the existing Book and Employee use cases, preserving
      their intended CQRS/Event Sourcing behavior.
- [x] Check command validation, event application, query projections, not-found
      behavior, and consistent error responses.
- [x] Add focused unit and service-level tests for behavior that is missing or
      incorrect; do not treat generated application-context tests as coverage
      of business behavior.

**Exit criteria:** the existing services build; their implemented APIs and
domain behavior have focused tests; configuration can be supplied safely
outside source code.

**Progress (2026-12-04):**

- Added an explicit Lombok annotation-processor path to `commonservice`'s
  Maven Compiler Plugin configuration. This resolves the prior compile failure
  where the Lombok-generated `ErrorMessage` constructor was unavailable.
- Verified `commonservice` with `clean install`, then ran the existing tests in
  `bookservice` and the local `employeeservice`; each reported one test, zero
  failures, and zero errors. Their current tests are context-load smoke tests,
  not business-logic coverage.
- `employeeservice` logged that Axon Server was unavailable and retried its
  event processor during the context test; the test process still completed
  successfully. Axon-backed behavior still needs infrastructure-backed
  verification.
- Completed the next Book/Employee review slice:
  - Book aggregate now publishes create, update, and delete events, validates
    required command fields, preserves availability when an update omits it,
    and marks deleted aggregates as deleted.
  - Employee aggregate now validates and handles create, update, and delete;
    its delete event removes the aggregate. Added Employee list/detail query
    endpoints and projections.
  - Book and Employee detail queries now return HTTP 404 for missing records.
    The Book component scan typo that excluded shared exception advice is
    corrected, and async-wrapped `ResponseStatusException`s retain their HTTP
    status in the common advice.
  - Added request constraints and focused aggregate, query projection,
    validation, and common error-advice tests.
- Latest verification with IntelliJ JDK 25.0.3 and the isolated Maven
  repository: `commonservice clean install` passed (3 tests); `bookservice
  clean test` passed (9 tests); `employeeservice clean test` passed (9 tests).
  Employee's Spring context test still logs Axon Server as unavailable, so
  live event-store/projection integration remains unverified.
- Connected to the user's running Axon Server (`localhost:8024`, gRPC `8124`)
  and verified live Book and Employee create → list/detail → update → delete
  flows. Both detail endpoints returned HTTP 404 after deletion, with the
  expected not-found response. A second Book update omitted `isReady` and the
  projection correctly preserved the prior `false` value. These checks verify
  the Optional-based query handling against Axon, not only in unit tests.
- At this point, Maven/library compatibility review, externalized service
  configuration, and automated service-level tests were still outstanding;
  they were completed below.
- Compatibility review: aligned all modules on Spring Boot `3.5.16`; aligned
  Spring Cloud users on `2025.0.3`, which supports Spring Boot `3.5.x`; and
  upgraded Book/Employee Axon dependencies from `4.12.2` to `4.13.2`. The
  Maven Wrapper is `3.9.11` in all four modules. Removed Guava from Book and
  Employee because no source imports it, and removed Common's unused AOP
  starter. Common remains limited to shared API error advice and its response
  model.
- Externalized service ports, Eureka URL, Axon Server addresses, H2 datasource
  URLs/credentials, DDL mode, and H2 console toggles through environment
  variable placeholders with local-development defaults. Added setup and
  test-command documentation to the root README; do not use the H2 defaults
  or leave its console enabled in deployments.
- Added HTTP API integration tests for Book and Employee covering command
  mapping, request validation, and 404 responses. They mock Axon gateways to
  run independently of infrastructure; aggregate and projection tests remain
  separate. Final test results with JDK 25.0.3 and the isolated Maven
  repository: Common 3, Book 13, Employee 13, and Discovery 1 tests all pass.
- Re-ran live Book and Employee CRUD through Axon using the upgraded Spring
  Boot `3.5.16`, Spring Cloud `2025.0.3`, and Axon `4.13.2`; both services
  passed create/list/detail/update/delete, return 404 after deletion, and Book
  preserves `isReady=false` when omitted on update. Environment-overridden
  service ports were also exercised successfully.

### Phase 2 - API Gateway and service discovery

**Status:** Complete

- [x] Confirm the current Discovery service configuration and service
      registration behavior.
- [x] Add an API Gateway service if it is still missing after Phase 0.
- [x] Route only to services and endpoints that actually exist.
- [x] Verify the Redis-backed request rate limiter against the running Redis
      container; a live Gateway request burst produced HTTP 429 responses.
- [x] Verify gateway-to-service routing and service discovery with tests or a
      repeatable local smoke-test procedure.

**Exit criteria:** services register with Discovery and the Gateway can route
to the available APIs using documented configuration.

**Progress (2026-12-04):**

- Added `api-gateway` on Spring Boot `3.5.16` / Spring Cloud `2025.0.3` with
  Spring Cloud Gateway WebFlux, Eureka discovery, and load balancing. Explicit
  routes expose only the existing Book and Employee API paths; service URIs
  and Gateway port can be overridden through environment variables.
- Added Gateway context and HTTP routing integration tests. Tests pass with
  a local stub backend and do not depend on Eureka being available.
- Live verification: Discovery started and Book, Employee, and API Gateway
  all appeared in the Eureka registry. Through the Gateway, both service
  endpoints passed create, detail, update, delete, and not-found (404) checks.
- Adopted the reference Gateway's Redis token-bucket policy: 10 requests per
  second, burst capacity 20, one requested token per request, keyed by remote
  client IP. Added Redis reactive client configuration and a Gateway test for
  HTTP 429 behavior. Live verification completed against the user's Docker
  Redis container: Gateway connected to Redis, created token-bucket keys, and
  returned HTTP 429 after the configured test burst (1 request/second, burst
  2). Downstream services were not running during this isolated limiter test,
  so requests admitted by the limiter returned HTTP 503 at service discovery;
  end-to-end Gateway routing had already been verified separately.

### Phase 3 - Borrowing workflow and Saga

**Status:** Complete

- [x] Define the borrowing domain model and its API from the agreed library
      workflow: Employees borrow available Books and may return them.
- [x] Add the Borrowing service and required commands, events, aggregate, and
      persistence/event-store configuration.
- [x] Implement the distributed workflow as a Saga with explicit success,
      rejection, and compensation paths.
- [x] Define how the workflow validates book availability and employee
      eligibility, based on the capabilities completed in Phase 1.
- [x] Test successful borrowing, rejected borrowing, downstream failure,
      compensation/rollback, and duplicate/replayed command handling.
- [x] Verify the distributed borrow/reject/return flows against a live Axon
      Server with Book and Employee services running.
- [x] Document eventual-consistency expectations and observable outcomes for
      clients.

**Exit criteria:** the borrowing workflow is repeatable and its success and
failure paths are covered by automated tests.

**Progress (2026-12-05):**

- Fixed Axon XStream deserialization of shared integration messages by
  registering the Common integration package while retaining each service's
  own auto-configuration package. Retaining those service packages is
  necessary for Spring Data JPA to discover each service's repositories.
- After the fix, tests passed: Book 19, Employee 14, and Borrowing 22.
- Verified against the running Axon Server, Eureka, Book, Employee, and
  Borrowing services: an eligible Employee borrowed an available Book and the
  Book became unavailable; a second attempt for that Book was rejected; an
  ineligible Employee was rejected; and returning the borrowed Book reached
  `RETURNED` and made the Book available again.

### Phase 4 - User identity and authorization

**Status:** Complete

- [x] Confirm which APIs should be public and which require authentication.
- [x] Add Keycloak JWT resource-server integration and role authorization for
      the agreed API requirements.
- [x] Verify live JWT signature, issuer, and audience validation using a token
      issued by the configured Keycloak realm.
- [x] Test unauthenticated, authenticated, and unauthorized requests through
      the Gateway and directly exposed services using decoded JWT test tokens.
- [x] Keep local identity-provider credentials and signing material out of Git.

**Exit criteria:** protected APIs enforce the documented authorization rules,
and security behavior has automated coverage.

**Progress (2026-12-05):**

- Decisions: require authentication on every API; use self-hosted Keycloak;
  map `USER`/`ADMIN` realm roles from `realm_access.roles`; map a user's
  `employeeId` claim to the Employee record. `USER` can read Books and access
  only their own borrowings. `ADMIN` can manage Books and Employees and access
  borrowings for any Employee.
- Added JWT resource-server validation and role checks at both Gateway and
  service entry points. Issuer, JWK set URI, and required audience are
  configurable through `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`, and
  `KEYCLOAK_API_AUDIENCE`.
- Borrowing creation uses the authenticated user's `employeeId` claim; a
  `USER` cannot submit another Employee's ID. Borrowing lists are filtered by
  Employee, and detail/return operations hide another Employee's record from
  `USER`; `ADMIN` can access any record.
- Automated security/API tests passed: Book 21, Employee 16, Borrowing 31,
  Gateway 8. They exercise the real role converters and authorization filters
  with mock-decoded tokens.
- Live verification used a temporary Keycloak 26.3.3 realm and an actual
  signed access token. The matching issuer/audience token passed JWT decoding
  and reached role authorization (USER write returned 403); a token with the
  wrong audience, a modified signature, and a mismatched configured issuer
  each returned 401. The temporary server and credentials were removed and
  were not added to the repository.

### Phase 5 - Notifications and event messaging

**Status:** Complete

- [x] Identify which domain events need a notification and define their
      payload/ownership.
- [x] Add an in-app notification inbox to the Borrowing service, consuming its
      existing Axon events; no Kafka or email provider is required for this
      agreed scope.
- [x] Make event handling safe for retries and duplicate delivery.
- [x] Keep external broker, mail, and template credentials out of scope; the
      in-app delivery path requires no external provider secrets.
- [x] Test event-to-notification mapping, persistence, duplicate replay,
      ownership, read-state changes, and failure propagation without requiring
      live external email delivery.

**Exit criteria:** selected events result in predictable notifications, and
message failures do not corrupt domain state or silently appear successful.

**Progress (2026-12-05):**

- Agreed notifications: borrowing approval, rejection, and return; delivery is
  an in-app inbox scoped by the signed `employeeId` claim.
- Added the inbox to Borrowing service and reused its Axon events. Stable IDs
  derived from event type and borrowing ID prevent replay from creating
  duplicates. The notification processor uses propagating error handlers so a
  persistence failure is not acknowledged as a successful notification.
- Added `GET /api/v1/notifications` and
  `PATCH /api/v1/notifications/{notificationId}/read`; foreign notification
  IDs are hidden with 404. Gateway routes and rate-limits the new endpoint.
- Borrowing tests pass (42) for event mapping, JPA persistence, replay
  idempotence, failure propagation, authorization, and read behavior; Gateway
  tests pass (9), including route and access-control checks.
- Live Compose verification completed with a signed Keycloak `USER` token:
  an eligible employee borrowed an available book, reached `BORROWED`, and
  received `BORROWING_APPROVED` in the employee-scoped inbox. Returning the
  book reached `RETURNED` and produced `BORROWING_RETURNED` in that inbox.
  The raw inbox response contained both notification types for the same
  borrowing ID.

### Phase 6 - Local infrastructure and end-to-end operation

**Status:** Complete

- [x] Add or update Dockerfiles and Compose configuration for the services
      actually implemented.
- [x] Include only required infrastructure (for example Axon Server, Kafka,
      Redis, database, or identity provider) and document why each is needed.
- [x] Check service names, ports, Docker build contexts, startup dependencies,
      and health/readiness behavior.
- [x] Pin infrastructure image versions where practical instead of relying on
      floating `latest` tags.
- [x] Provide a safe example environment file with placeholders only; ensure
      real local secrets remain ignored by Git.
- [x] Verify the documented start, status, and shutdown commands on a clean
      local setup.

**Exit criteria:** a developer can start the required stack from documented
instructions and reach the core flows without undocumented manual edits.

**Progress (2026-12-05):**

- Added a root Dockerfile and Compose stack for Axon Server, Redis, Keycloak,
  Eureka, Gateway, and the Book, Employee, and Borrowing services. Kafka and a
  separate database server are not needed for the implemented flows. Images
  are version-pinned; H2 and Axon data use named volumes.
- Added `.env.example`, ignored local `.env` credentials, imported the
  Keycloak realm, and configured the required `employeeId` profile attribute
  with a one-shot initializer.
- Axon Server 2024.2.6 requires `AXONIQ_AXONSERVER_STANDALONE=true` to elect
  local `_admin` and `default` context leaders. With that setting, a fresh
  server and the existing persistent volumes both initialized `default`; an
  Axon-backed Book list query succeeded without deleting persisted volumes.
- Verified Compose configuration/build and a full stack start. Every container
  became healthy and Book, Employee, Borrowing, and Gateway registered with
  Eureka. A real Keycloak `USER` token with the expected issuer, audience,
  role, and `employeeId` read Books through both the service and Gateway
  (HTTP 200), read the notification inbox (HTTP 200), and was denied an
  admin-only Book write (HTTP 403). Temporary test identities were removed.
- Completed the end-to-end borrowing, approval-notification, return, and
  return-notification flow through the Gateway. The test Book, Employee,
  Borrowing, and notifications remain in the named local data volumes for
  inspection; temporary Keycloak users and client were removed.
- Stopped only the Event-Libris Compose project after verification; named
  volumes were retained, and the unrelated Redis container remained running.
- A fresh Windows checkout exposed CRLF line endings in the Keycloak profile
  initializer, causing Bash to reject `set -euo pipefail`. Added a root
  `.gitattributes` rule to keep shell scripts LF-only; the initializer then
  completed successfully in a fresh isolated Compose project.

### Phase 7 - Quality, documentation, and final verification

**Status:** Complete

- [x] Add or update unit, integration, and end-to-end tests for the agreed
      core flows.
- [x] Review validation, error handling, logging, timeouts, retry behavior, and
      service health reporting.
- [x] Update the root README with architecture, prerequisites, setup, service
      ports, configuration, APIs, and test commands.
- [x] Document intentional differences from the reference project.
- [x] Run Maven tests/package for every service and the available
      end-to-end/Compose checks; record any environment-dependent checks that
      could not be run.
- [x] Review the final diff to ensure unrelated files, generated build output,
      and secrets have not been included.

**Exit criteria:** the repository builds as far as the available environment
allows; tests and remaining limitations are documented; setup instructions
match the implementation.

**Progress (2026-12-05):**

- The service suites passed earlier in this work: Common 3 tests, Book 21,
  Employee 16, Borrowing 42, Gateway 9, and Discovery passed (its test count
  was not recorded). All Compose images built successfully.
- Completed live Compose health/readiness, Eureka, Keycloak JWT, role
  authorization, Book read, and end-to-end borrowing/notification/return
  checks. The stack was shut down without removing its data volumes.
- Updated the README with Compose prerequisites, port mapping, infrastructure
  roles, setup/status/log/shutdown commands, and data-retention guidance. It
  also documents the intentional absence of Kafka, email delivery, and a
  separate database server for the selected scope.
- `git diff --check` passed. The pre-existing untracked `.idea/` directory was
  preserved; no build output, local `.env`, or real credentials were added.
- After merging, fetched and fast-forwarded local `main` to `86658ea`
  (`origin/main`). Re-ran `commonservice clean install` and `clean test` for
  Book, Employee, Discovery, Gateway, and Borrowing: 92 tests passed with zero
  failures or errors. `docker compose --env-file .env.example config --quiet`
  also passed. Tests used IntelliJ's bundled JDK 25.0.3 because `JAVA_HOME`
  was unset; the Maven projects target Java 21.
- Ran 48 live HTTP checks against the isolated Compose stack, covering every
  public route across Book, Employee, Borrowing, and Notifications; CRUD,
  validation/not-found responses, USER/ADMIN authorization and ownership,
  Saga success/rejection/return, notification read state, Gateway routing,
  and direct-service authorization all passed. Removed only the isolated test
  project's containers and volumes afterward; the existing named volumes and
  unrelated Redis container were preserved.
- Reorganized the root README around the system architecture, service
  responsibilities, borrowing flow, Compose quick start, Keycloak setup,
  complete API route/role reference, example payloads, and reliable PowerShell
  test commands to make first-time project onboarding clearer. Added an
  original Mermaid architecture diagram, concise capability highlights, and
  a technology summary.

## 5. Capability map

| Capability | Reference project area | Event-Libris target | Planned phase |
|---|---|---|---|
| Shared models and error handling | `commonservice` | `commonservice` | 1 |
| Book management with CQRS/Event Sourcing | `bookservice` | `bookservice` | 1 |
| Employee management with CQRS/Event Sourcing | `employeeservice` | Local `employeeservice`; reconcile remote branch first | 0-1 |
| Service registration/discovery | `discoverserver` | `discoveryserver` | 2 |
| API routing and request controls | `apigateway` | `api-gateway` (routing and Redis rate limiting implemented and verified) | 2 |
| Borrowing workflow and Saga | `borrowingservice` | New service (implemented and live Axon-verified) | 3 |
| User authentication/authorization | `userservice` | Keycloak OIDC realm; JWT validation at Gateway and service APIs | 4 |
| Event-based notifications | `notificationservice` | Borrowing service in-app inbox consuming Axon events | 5 |
| Event store, broker, cache, database, containers | Root Compose/configuration | Root infrastructure configuration | 6 |
| Project setup and usage docs | Reference README | Root `README.md` | 7 |

## 6. Verification strategy

- For Java changes, run the affected service's Maven wrapper tests first, then
  package/build that service.
- After cross-service changes, run the relevant integration tests and a
  repeatable local smoke test.
- For Compose changes, validate the Compose configuration before starting the
  stack; record any checks skipped because Docker or external infrastructure is
  unavailable.
- Preserve the baseline from Phase 0 so pre-existing failures are not
  misreported as regressions.
- Do not claim a feature is complete based only on successful compilation;
  verify the relevant observable behavior.

## 7. Progress and decisions

| Phase | Status | Notes / verification |
|---|---|---|
| 0 - Baseline and reconciliation | Complete | Local main matches origin/main; local-only Employee work preserved. Baseline Common compilation issue was resolved in Phase 1; Discovery baseline test passed. |
| 1 - Foundations and existing services | Complete | Aligned Spring Boot 3.5.16, Spring Cloud 2025.0.3, and Axon 4.13.2; removed unused Guava/AOP dependencies; documented and externalized environment-specific settings. Common (3), Book (13), Employee (13), Discovery (1) tests pass. Book/Employee HTTP API tests and upgraded-version Axon CRUD checks pass. |
| 2 - Gateway and discovery | Complete | Gateway routes and Eureka registration verified for Book and Employee, in automated tests and live Axon/Eureka smoke test. Redis token-bucket rate limiting verified against the live Redis container; HTTP 429 observed after the test burst. |
| 3 - Borrowing workflow and Saga | Complete | Added the Borrowing CQRS service, cross-service eligibility and book reservation contracts, and borrow/return Sagas. Employee eligibility requires `isDisciplined=true`; APIs return 202 and expose eventual status. Common 3, Book 19, Employee 14, Gateway 5, and Borrowing 22 tests pass. Live Axon verification passed for eligible borrow, unavailable-book rejection, ineligible-employee rejection, and return with Book readiness restored. |
| 4 - User identity and authorization | Complete | Mock-token API/security tests pass; live Keycloak token accepted only with the configured issuer, signature, and audience. Wrong issuer, audience, and signature rejected; role enforcement returned 403. |
| 5 - Notifications and messaging | Complete | In-app notifications for approved/rejected/returned borrowing events; owner-scoped inbox and idempotent read updates. Borrowing (42) and Gateway (9) tests pass. Compose verified approval and return notifications end to end. No Kafka or email infrastructure was added for the agreed scope. |
| 6 - Local infrastructure | Complete | Compose startup, healthy services, Eureka registration, Keycloak JWT authorization, Book reads, and approved borrowing/return notification flows verified; LF-only shell-script checkout rule added after Windows exposed CRLF startup failure. Isolated test stack stopped and its temporary volumes removed; original named volumes retained. |
| 7 - Quality and documentation | Complete | Service suites re-run on updated main (92 tests, zero failures/errors); 48 live API checks passed; Compose configuration validated; README updated; end-to-end flows verified; `git diff --check` passed. |

### Decision log

| Decision | Rationale | Date |
|---|---|---|
| Use the reference project for architecture and behavior, not verbatim source copying, unless permission or an applicable license is established. | The reference repository currently has no root `LICENSE` file. | |
| Only an existing Employee with `isDisciplined=true` may borrow a Book. | The user approved using the existing discipline field as the eligibility rule. | 2026-12-05 |
| Borrowing endpoints acknowledge with HTTP 202 and expose progress through the borrowing query API. | The Saga spans services and completes asynchronously; clients need an observable pending state. | 2026-12-05 |
| Share the Axon eligibility query and Book reservation commands through Common. | Axon Server distributes messages by their shared message types across independently running services. | 2026-12-05 |
| Require Keycloak authentication for all APIs; grant `USER` read access to Books and ownership-scoped Borrowing access, with `ADMIN` managing Books/Employees and accessing all Borrowings. | Protect Employee data and prevent callers from borrowing or accessing records for another Employee. `employeeId` is supplied by the signed token for normal users. | 2026-12-05 |
| Notify on borrowing approval, rejection, and return using a persistent in-app inbox scoped by `employeeId`. | The user selected these lifecycle outcomes and the in-app inbox channel; the Employee profile has no email address. | 2026-12-05 |
| Implement the inbox in Borrowing service and consume existing Axon events instead of introducing Kafka. | Notifications are limited to Borrowing-owned events; reusing the existing event bus avoids an unnecessary broker and cross-service event-contract dependency. | 2026-12-05 |
