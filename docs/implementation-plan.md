# Event-Libris - Implementation Plan

## 1. Goal and scope

Extend the existing Event-Libris application with the infrastructure and
capabilities that are useful from the reference project, without replacing the
working Axon-based borrowing flow or duplicating Keycloak's identity features.
Implement the phases incrementally; resolve the decision gates before starting
the affected phase.

The planned additions are Kafka-based downstream event delivery, email
notifications, selective OpenFeign use, SpringDoc API documentation, and
Kubernetes deployment manifests. The User Profile Service backed by
PostgreSQL is implemented. Guava is deliberately not a goal by itself:
add it only if a specific requirement needs a Guava capability not already
provided by the JDK or existing dependencies.

## 2. Current baseline

The current repository already contains:

- Book, Employee, Borrowing, User, Common, Discovery, and API Gateway services.
- Java 21, Spring Boot 3.5.x, Spring Cloud 2025.x, Axon Framework 4.13.x,
  Axon Server, Eureka, and CQRS/Event Sourcing.
- A borrow/return Saga, Keycloak JWT authentication and authorization, and an
  owner-scoped in-app notification inbox.
- Redis-backed Gateway rate limiting, H2 read-model databases, Dockerfiles,
  Docker Compose, and a root README.
- Lombok and Bean Validation in relevant services.

OpenFeign was skipped. Kubernetes deployment manifests support a local k3s
cluster managed by k3d.

**Baseline status:** repository inventory and dependency/configuration checks
completed on 2026-12-05. User Service implementation and targeted verification
are recorded in Phase 2 below. SpringDoc and Kafka verification are recorded in
Phases 1 and 4. Email delivery implementation and verification are recorded in
Phase 5. The local Kubernetes deployment is verified in Phase 6.

## 3. Design principles

1. Keep Keycloak as the source of authentication, credentials, and realm
   roles. The User Service must not store passwords or independently
   authenticate users.
2. Keep Axon Server as the command/event transport for the existing domain
   workflow and Saga. Kafka is an integration/streaming path, not a second
   transport for the same Saga commands.
3. Keep the existing in-app notification inbox. Email is an additional
   delivery channel and must not change borrowing status or Saga completion.
4. Do not introduce a dependency or service solely to match the reference
   technology list. Define its use case and failure behavior first.
5. Externalize credentials and environment-specific configuration. Do not
   commit real SMTP, database, Keycloak, or broker secrets.
6. Preserve current APIs and behavior. Add focused tests and update
   `README.md` and this plan as each phase is completed.

## 4. Phases

### Phase 0 - Confirm integration decisions

**Status:** Completed

- [x] Decide to add an application user-profile domain for email, display
      name, and Employee association; keep authentication and realm roles in
      Keycloak.
- [x] Decide which domain events need to be published to Kafka and who will
      consume them. Keep Axon as the source for internal Saga messaging.
      (Axon `BorrowingApprovedEvent` and `BorrowingReturnedEvent` map to Kafka integration types `BookBorrowedEvent` and `BookReturnedEvent` on `book-borrowed-topic` and `book-returned-topic`).
- [x] Choose the email delivery provider/configuration and define behavior
      when delivery fails.
      (Spring Mail + FreeMarker templates in an isolated notification worker service; delivery failures log/retry to dead-letter storage without affecting borrowing/Saga status).
- [x] Confirm the synchronous use case that justifies OpenFeign. Candidate:
      a user-profile operation that needs an Employee lookup; do not add
      Feign if the existing Axon query is the correct interaction.
      (Decision: Skipped. Axon Query Bus and JWT `employeeId` claims provide efficient in-memory and event-sourced lookups. OpenFeign is not needed for core domain operations).
- [x] Choose the Kubernetes target (local development cluster or another
      environment) and identify which stateful infrastructure will be
      deployed in-cluster versus supplied externally.
      (Target: Local development cluster (Minikube / k3s) with stateful services (Axon, Postgres, Redis, Keycloak, Kafka) using PersistentVolumeClaims, ConfigMaps, and Secrets).

**Exit criteria:** data ownership, event boundaries, delivery guarantees,
service-to-service calls, and deployment assumptions are recorded before
implementation begins.

### Phase 1 - SpringDoc API documentation

**Status:** Completed

- [x] Add a compatible SpringDoc OpenAPI dependency to the API services that
      expose public endpoints.
- [x] Document request/response schemas, validation errors, authorization
      requirements, and asynchronous borrowing statuses.
- [x] Configure the OpenAPI bearer-JWT security scheme without exposing
      credentials or weakening runtime authorization.
- [x] Decide which API documentation endpoints are available in local
      development and disable or restrict them in deployment environments.
- [x] Verify the generated OpenAPI documents and Swagger UI for the Gateway
      and direct service APIs that are intended to be documented.
- [x] Update the README with local documentation URLs and access requirements.

**Exit criteria:** generated API specifications match the implemented routes,
schemas, and security behavior.

**Progress:** Added SpringDoc for the four HTTP APIs and a Gateway Swagger UI
with same-origin specification routes. The documentation is disabled by default
and opt-in for local development via `API_DOCS_ENABLED`. Runtime API role and
ownership checks still apply. See the README for the URLs and token requirements.

**Verification (2026-12-05):**

- Maven tests passed in Java 21 for Common, Book, Employee, Borrowing, User,
  and API Gateway.
- Validated the Compose configuration and built and started an isolated test
  stack. Verified Swagger UI HTML and JavaScript, all four OpenAPI JSON
  documents directly and through the Gateway, bearer security, request and
  validation schemas, and the asynchronous borrowing and return responses.
- With documentation enabled, unauthenticated requests to business APIs still
  returned HTTP 401. With documentation disabled, the Gateway and all four
  services denied anonymous access to documentation. The test stack was stopped.

### Phase 2 - User profile service and PostgreSQL

**Status:** Completed

- [x] Proceed after the user confirmed a profile service separate from
      Keycloak identity.
- [x] Define a profile model keyed by the validated Keycloak subject (`sub`);
      derive Employee association from the signed `employeeId` claim.
- [x] Add a separately deployable User Service and persistent PostgreSQL schema.
      Keep identity, password, and realm-role management in Keycloak.
- [x] Add authenticated self-profile APIs with explicit owner authorization;
      do not trust a caller-supplied user ID over the validated JWT identity.
- [x] Externalize PostgreSQL connection settings and credentials; configure
      migrations/schema initialization and persistent local development data.
- [x] Add API tests for profile creation, updates, access control,
      validation, missing records, and database persistence.
- [x] Add the service and PostgreSQL to Compose with health checks and documented
      startup dependencies.

**Exit criteria:** profile data persists across restarts, is linked safely to
Keycloak identity, and cannot be read or changed by another user.

**Progress (2026-12-05):**

- Added the `userservice` Spring Boot module with `GET` and `PUT
  /api/v1/users/me`. Profiles are keyed by token `sub`; request bodies cannot
  set the user ID or Employee ID. Employee association is copied from the
  validated JWT claim. Keycloak remains the authority for authentication and
  roles.
- Added Bean Validation for email and display name, JPA persistence, a Flyway
  migration, PostgreSQL runtime configuration, and an H2 default for local tests.
- Added PostgreSQL and User Service to Compose with required local-only credentials,
  persistent storage, health checks, and Gateway discovery/routing/rate
  limiting. Updated API and setup documentation.
- Switched User Service runtime and Compose configuration to PostgreSQL (`postgres:17.5-alpine`), including the JDBC driver, Flyway's
  PostgreSQL module, health check, connection URL, environment example, and
  documentation.
- Verified PostgreSQL startup and schema migration V1 application.
- Verified full workspace regression test suite: 100% tests passed across all 6 modules (`commonservice`, `bookservice`, `employeeservice`, `borrowingservice`, `userservice`, `api-gateway`). Phase 2 is complete.

### Phase 3 - Selective OpenFeign integration (decision-gated)

**Status:** Skipped per Phase 0. The existing Axon Query Bus and JWT claims cover the confirmed use cases.

- [ ] Confirm a synchronous REST call that cannot be handled more safely or
      simply by the existing Axon command/query flow.
- [ ] Add Spring Cloud OpenFeign only to the caller that needs that
      interaction; use service discovery/load balancing where appropriate.
- [ ] Define timeouts, error mapping, and behavior when the target service is
      unavailable. Do not silently substitute success or stale identity data.
- [ ] Protect internal endpoints and prevent credentials or user identity
      from being accepted from untrusted forwarding headers.
- [ ] Add focused client tests and a service-level integration check.

**Exit criteria:** the selected synchronous interaction works through service
discovery and has explicit timeout and failure behavior. If no valid use case
is confirmed, record the decision and leave OpenFeign out.

### Phase 4 - Kafka event integration

**Status:** Completed

- [x] Define the v1 integration event contract and the two downstream topics.
- [x] Add pinned Kafka and ZooKeeper images to local Compose with health
      checks, persistent volumes, topic provisioning, and a configurable host port.
- [x] Add Spring Kafka and a dedicated Axon tracking processor that publishes
      the selected events with a stable event ID.
- [x] Keep Kafka publication outside the Sagas and define at-least-once delivery.
- [x] Verify real Kafka publication and consumption, v1 serialization,
      replay identity, and recovery from publishing failure.
- [x] Document the Axon and Kafka boundaries, delivery guarantees, and local inspection.

**Implementation:** The `borrowing-kafka` tracking processor translates the existing
Axon `BorrowingApprovedEvent` and `BorrowingReturnedEvent` into versioned Kafka
integration events. It retries failed publishes through Axon tracking without
changing the Saga or inbox. Kafka acknowledgements precede Axon token commits,
so downstream consumers must deduplicate on the stable `eventId`.

Durable consumer deduplication, retry, and dead-letter handling are carried
forward to Phase 5, where the email worker will own those behaviors.

**Verification (2026-12-05):**

- All 43 Borrowing Service Maven tests passed on Java 21. The new embedded
  Kafka test verifies that the processor retries a missing topic while the
  read model and inbox keep updating. It also verifies both v1 messages and
  stable identity on duplicate delivery.
- Docker Compose configuration and startup passed. A clean Kafka broker
  provisioned both topics. With Kafka stopped, live authenticated Gateway
  calls completed borrowing and return. After restarting Kafka, both
  lifecycle events were consumed from their respective topics with the
  expected keys and payloads. The isolated test stacks were stopped.


### Phase 5 - Email notification service

**Status:** Completed

- [x] Require current opt-in for the linked employee and the verified Keycloak
      email. Skip historical, missing, and ambiguous recipients.
- [x] Add a separate Kafka consumer and preserve the in-app notification inbox.
- [x] Add FreeMarker templates and environment-configured Spring Mail.
- [x] Persist deduplication and SMTP attempt state in PostgreSQL. Retry known
      transient failures and publish permanent, exhausted, or unconfirmed
      deliveries to the corresponding dead-letter topic.
- [x] Keep credentials and recipient addresses out of delivery error logs.
- [x] Verify recipient selection, both templates, replay handling, SMTP failures,
      and dead-letter delivery.
- [x] Add an optional Compose email profile with Mailpit and document external
      SMTP and PostgreSQL configuration.

**Verification (2026-12-05):**

- All four User Service tests and the worker's embedded Kafka integration test
  passed on Java 21. They covered authenticated consent, historical and
  ambiguous recipients, SMTP 450 retry, SMTP 550 rejection, duplicate events,
  and unconfirmed outcomes.
- The isolated Compose email profile passed readiness checks. Live authenticated
  Gateway calls set consent and completed borrowing and return. Mailpit received
  exactly two rendered messages for the linked recipient. Replaying a Kafka
  record kept the count unchanged, and an invalid event reached the DLT.
- SMTP and the delivery ledger have independent commits. A replay of a
  `SENDING` row is routed to the DLT for review because SMTP acceptance
  cannot be established reliably.


### Phase 6 - Kubernetes deployment

**Status:** Completed

- [x] Select the target cluster and decide whether Axon Server, Kafka,
      Zookeeper, PostgreSQL, Redis, and Keycloak are in-cluster or managed
      externally.
- [x] Add Kubernetes manifests or a maintainable chart for application
      services, service discovery, configuration, and required networking.
- [x] Use ConfigMaps for non-secret settings and Secrets/external secret
      management for credentials. Commit placeholders only.
- [x] Configure readiness/liveness probes, resource requests/limits,
      persistent storage where required, and safe service exposure.
- [x] Verify startup ordering through readiness and retry behavior rather
      than assuming Compose-style dependency ordering.
- [x] Deploy to the selected local/test cluster and verify health, service
      discovery, JWT validation, key API paths, and an end-to-end borrowing
      flow.
- [x] Document deploy, update, inspect, and teardown commands and clearly
      distinguish development manifests from production recommendations.

**Exit criteria:** the selected cluster can run the approved application
scope with healthy services, safe configuration, and verified core flows.

**Verification (2026-12-06):**

- Deployed with Kustomize to k3s v1.35.2+k3s1 on k3d v5.8.3. The server-side
  manifest dry run passed. All 14 Deployments became available, all 11 PVCs
  bound to local-path storage, and both bootstrap Jobs completed. Services
  use ClusterIP. Verified the platform-specific application image import
  on Docker Desktop.
- Confirmed Eureka registration for the four API services and routing
  through the Gateway. The Gateway rejected missing, invalid, and
  wrong-audience tokens with 401 and rejected a USER on the admin Employee
  route with 403. During startup the Gateway briefly returned 503 until its
  discovery cache refreshed. The README records this behavior.
- Created a Book and eligible Employee, linked a USER, enabled email on
  the verified profile, and observed `PENDING` → `BORROWED` →
  `RETURN_PENDING` → `RETURNED` through the Gateway. The inbox contained
  approval and return events. Mailpit captured the expected two emails
  per synthetic recipient, and PostgreSQL recorded them as sent.

### Phase 7 - Final regression and documentation

**Status:** Completed

- [x] Run affected Maven test suites, then the full service test set.
- [x] Validate Compose configuration and build/start the approved local stack.
- [x] Run integration checks for Axon Saga behavior, Kafka delivery, email
      outcomes, authorization, and any Kubernetes deployment in scope.
- [x] Review dependency versions for compatibility with the repository's
      Spring Boot/Spring Cloud release train.
- [x] Update README architecture, service inventory, setup, ports, API docs,
      secrets/configuration, and known limitations.
- [x] Review the final diff for unrelated files, generated output, and secrets;
      record actual test results and unresolved blockers below.

**Exit criteria:** documentation matches the implemented system and all
verification results and limitations are accurately recorded.

**Verification (2026-12-06):**

- Ran Maven 3.9.11 on Java 21 against all eight Maven projects in a temporary
  container. All 99 tests passed with zero failures, errors, or skips.
  Counts were Common 3, Book 21, Employee 16, Borrowing 43, User 4, Gateway 10,
  Discovery 1, and Notification Worker 1. The integration suites exercised
  Kafka publish recovery, replay and deduplication, SMTP retry and rejection,
  and dead-letter routing.
- Validated the canonical `event-libris-local` Compose configuration and
  rebuilt and started it with `Run-Event-Libris.cmd`. All 14 long-running
  services became healthy and the Keycloak setup job exited with code 0.
  Verified Swagger UI and the four generated specifications both directly
  and through the Gateway.
- On Compose and Kubernetes, verified 401 for missing, invalid, and
  wrong-audience tokens, and 403 for a USER accessing the admin Employee API.
  Verified an opted-in user's borrow and return through the Gateway, both
  inbox entries, both Kafka v1 messages, and both Mailpit templates.
  PostgreSQL recorded both Compose deliveries as `SENT`.
- Kubernetes accepted a server-side dry run. Imported the freshly built
  application images and rolled out all seven application Deployments.
  Confirmed all 14 Deployments available, both setup Jobs complete, and the
  Gateway's disabled documentation route protected by default.
- Confirmed compatibility of Spring Boot 3.5.16 and Spring Cloud 2025.0.3
  against the supported version matrix. SpringDoc 2.8.17 and Axon 4.13.2
  match the Spring Boot generation. Spring Cloud 2025.0 open-source support
  ended on June 30, 2026. The README records the pinned local baseline.
  [Spring Cloud compatibility](https://spring.io/projects/spring-cloud/) ·
  [Spring Cloud 2025.0.3 release notes](https://spring.io/blog/2026/06/11/spring-cloud-2025-0-3-aka-northfields-has-been-released/) ·
  [SpringDoc compatibility](https://springdoc.org/v2/faq.html) ·
  [Axon compatibility](https://docs.axoniq.io/axon-framework-reference/4.13/spring-boot-integration/)
- Reviewed the diff for generated output, IDE files, and credentials. Stopped
  the Compose stack after testing and retained its containers and volumes.

## 5. Progress summary

| Phase | Status | Dependencies |
|---|---|---|
| 0 - Confirm integration decisions | Completed | User-profile scope, Kafka downstream events, Spring Mail architecture, Feign decision (skipped), and K8s target confirmed. |
| 1 - SpringDoc API documentation | Completed | Opt-in Swagger UI and four service specifications verified directly and through the Gateway. |
| 2 - User profile service and PostgreSQL | Completed | User profile service, PostgreSQL, Flyway, Docker Compose, and full regression test suite verified. |
| 3 - Selective OpenFeign integration | Skipped | Phase 0 confirmed OpenFeign is unnecessary; Axon Query Bus + JWT claims are used. |
| 4 - Kafka event integration | Completed | Phase 0. Publisher, topics, replay identity, and outage recovery verified. |
| 5 - Email notification service | Completed | Opt-in SMTP delivery, durable deduplication, and dead letters verified. |
| 6 - Kubernetes deployment | Completed | Local k3s deployment, JWT routing, borrowing and return, and email delivery verified. |
| 7 - Final regression and documentation | Completed | 99 tests passed and Compose/Kubernetes end-to-end flows verified. |

## 6. Decisions and constraints

| Topic | Current direction | Status |
|---|---|---|
| Authentication and roles | Keycloak remains the identity provider and authority for credentials and realm roles. | Existing design |
| User Service | Store application email, display name, and signed Employee association keyed by Keycloak `sub`; PostgreSQL persists profiles; Keycloak owns credentials and roles. | Completed |
| Internal domain messaging | Keep Axon Server for commands, events, queries, and the borrowing/return Saga. | Existing design |
| Kafka | Bridge Axon `BorrowingApprovedEvent` and `BorrowingReturnedEvent` to versioned Kafka integration events with at-least-once delivery. | Completed |
| Notifications | Preserve owner-scoped in-app inbox and deliver opted-in borrowing emails through a separate Kafka worker. | Completed |
| OpenFeign | Evaluated and skipped. Internal Axon messaging and JWT claim propagation meet all current service communication needs. | Skipped |
| Guava | Do not add solely for parity; add only for a demonstrated use case. | Deferred |
| Kubernetes | Single-node k3s through k3d with in-cluster dependencies and local-path persistent storage. | Completed |

## 7. Verification and plan maintenance

- Run the smallest relevant service tests after each implementation slice;
  run cross-service and infrastructure checks for cross-service changes.
- Validate the exact behavior and delivery guarantees, not only compilation.
- Mark checklist items complete only after their outcomes are verified.
- Update phase status and progress notes with actual commands/results,
  material decisions, and blockers. Keep unresolved decisions and unverified
  work unchecked.
- Preserve existing local work and follow the phase delivery instructions in
  [AGENTS.md](../AGENTS.md).
