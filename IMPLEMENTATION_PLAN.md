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
PostgreSQL is approved and under implementation. Guava is deliberately not a goal by itself:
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

The following are not currently implemented: Kafka/Spring Kafka/Zookeeper,
OpenFeign, email delivery with FreeMarker and Spring Mail, SpringDoc OpenAPI,
and Kubernetes manifests.

**Baseline status:** repository inventory and dependency/configuration checks
completed on 2026-12-05. User Service implementation and targeted verification
are recorded in Phase 2 below; the other additions remain unimplemented.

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

**Status:** In progress

- [x] Decide to add an application user-profile domain for email, display
      name, and Employee association; keep authentication and realm roles in
      Keycloak.
- [ ] Decide which domain events need to be published to Kafka and who will
      consume them. Keep Axon as the source for internal Saga messaging.
- [ ] Choose the email delivery provider/configuration and define behavior
      when delivery fails.
- [ ] Confirm the synchronous use case that justifies OpenFeign. Candidate:
      a user-profile operation that needs an Employee lookup; do not add
      Feign if the existing Axon query is the correct interaction.
- [ ] Choose the Kubernetes target (local development cluster or another
      environment) and identify which stateful infrastructure will be
      deployed in-cluster versus supplied externally.

**Exit criteria:** data ownership, event boundaries, delivery guarantees,
service-to-service calls, and deployment assumptions are recorded before
implementation begins.

### Phase 1 - SpringDoc API documentation

**Status:** Pending

- [ ] Add a compatible SpringDoc OpenAPI dependency to the API services that
      expose public endpoints.
- [ ] Document request/response schemas, validation errors, authorization
      requirements, and asynchronous borrowing statuses.
- [ ] Configure the OpenAPI bearer-JWT security scheme without exposing
      credentials or weakening runtime authorization.
- [ ] Decide which API documentation endpoints are available in local
      development and disable or restrict them in deployment environments.
- [ ] Verify the generated OpenAPI documents and Swagger UI for the Gateway
      and direct service APIs that are intended to be documented.
- [ ] Update the README with local documentation URLs and access requirements.

**Exit criteria:** generated API specifications match the implemented routes,
schemas, and security behavior.

### Phase 2 - User profile service and PostgreSQL

**Status:** In progress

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
- Verified `userservice clean test`: 3 tests passed, including profile
  create/update, caller isolation, input validation, and unauthenticated
  access. Verified Gateway tests: 10 passed, including the User API route.
- Verified Docker image build and an isolated MySQL + User Service startup
  before the requested database switch:
  Flyway applied migration V1 and the service's database-backed health check
  returned UP. The isolated test containers and volumes were removed.
- Switched User Service runtime and Compose configuration from MySQL to
  PostgreSQL (`postgres:17.5-alpine`), including the JDBC driver, Flyway's
  PostgreSQL module, health check, connection URL, environment example, and
  documentation. The PostgreSQL data directory uses a new named volume so an
  existing MySQL volume is not reused as an incompatible PostgreSQL data
  directory.
- Verified PostgreSQL startup in an isolated Compose project: PostgreSQL
  became healthy, Flyway successfully applied migration V1, and the User
  Service database-backed health endpoint returned UP. The temporary
  containers and volumes were removed.
- Remaining verification: run full regression tests and exercise the profile
  data across PostgreSQL restarts, then exercise the profile API with a signed
  Keycloak token through the running Gateway. Until then, the phase remains in
  progress.

### Phase 3 - Selective OpenFeign integration (decision-gated)

**Status:** Pending decision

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

**Status:** Pending

- [ ] Select the event contract and topic names for downstream integrations;
      publish only events needed outside the existing Axon workflow.
- [ ] Add pinned Kafka and Zookeeper images to local Compose, with health
      checks, persistent data where appropriate, and configurable ports.
- [ ] Add Spring Kafka configuration and a publisher/adapter that consumes
      selected Axon events and publishes versioned integration-event payloads.
- [ ] Keep Kafka publication out of Saga command handling. Define delivery as
      at-least-once unless a stronger mechanism is designed and verified.
- [ ] Make downstream consumers idempotent using stable event identifiers;
      configure retry and dead-letter behavior and ensure failures are visible.
- [ ] Test serialization, successful publication/consumption, duplicate
      delivery, retry/failure handling, and compatibility of event schemas.
- [ ] Document the distinction between Axon internal messages and Kafka
      integration events.

**Exit criteria:** selected lifecycle events reach Kafka consumers reliably
enough for the documented delivery guarantee, without changing borrow/return
Saga outcomes.

### Phase 5 - Email notification service

**Status:** Pending; depends on Phases 0 and 4 (and Phase 2 only if profiles
are selected as the source of recipient data)

- [ ] Define email-worthy events, recipients, consent/eligibility rules, and
      behavior for profiles without a deliverable email address.
- [ ] Add a separate notification worker/service consuming the agreed Kafka
      integration events; preserve the current in-app inbox.
- [ ] Add FreeMarker templates and Spring Mail configuration using
      environment-provided SMTP settings and secrets.
- [ ] Make email processing idempotent so retries or replayed events do not
      send duplicate messages; record delivery failure and retry outcomes.
- [ ] Avoid logging access tokens, SMTP credentials, or unnecessary personal
      data.
- [ ] Test template rendering, recipient selection, duplicate handling,
      transient/permanent mail failures, and dead-letter behavior using a
      local mail test server or mocked mail sender.
- [ ] Add the worker and any local mail test tooling to Compose only where
      useful for development; document production SMTP setup separately.

**Exit criteria:** eligible events generate the intended email once under
normal/retry conditions, while delivery failure remains observable and does
not corrupt borrowing state.

### Phase 6 - Kubernetes deployment

**Status:** Pending; depends on Phases 1-5 that are approved for deployment

- [ ] Select the target cluster and decide whether Axon Server, Kafka,
      Zookeeper, PostgreSQL, Redis, and Keycloak are in-cluster or managed
      externally.
- [ ] Add Kubernetes manifests or a maintainable chart for application
      services, service discovery, configuration, and required networking.
- [ ] Use ConfigMaps for non-secret settings and Secrets/external secret
      management for credentials. Commit placeholders only.
- [ ] Configure readiness/liveness probes, resource requests/limits,
      persistent storage where required, and safe service exposure.
- [ ] Verify startup ordering through readiness and retry behavior rather
      than assuming Compose-style dependency ordering.
- [ ] Deploy to the selected local/test cluster and verify health, service
      discovery, JWT validation, key API paths, and an end-to-end borrowing
      flow.
- [ ] Document deploy, update, inspect, and teardown commands and clearly
      distinguish development manifests from production recommendations.

**Exit criteria:** the selected cluster can run the approved application
scope with healthy services, safe configuration, and verified core flows.

### Phase 7 - Final regression and documentation

**Status:** Pending

- [ ] Run affected Maven test suites, then the full service test set.
- [ ] Validate Compose configuration and build/start the approved local stack.
- [ ] Run integration checks for Axon Saga behavior, Kafka delivery, email
      outcomes, authorization, and any Kubernetes deployment in scope.
- [ ] Review dependency versions for compatibility with the repository's
      Spring Boot/Spring Cloud release train.
- [ ] Update README architecture, service inventory, setup, ports, API docs,
      secrets/configuration, and known limitations.
- [ ] Review the final diff for unrelated files, generated output, and secrets;
      record actual test results and unresolved blockers below.

**Exit criteria:** documentation matches the implemented system and all
verification results and limitations are accurately recorded.

## 5. Progress summary

| Phase | Status | Dependencies |
|---|---|---|
| 0 - Confirm integration decisions | In progress | User-profile scope confirmed; Kafka, email, Feign, and Kubernetes decisions remain open. |
| 1 - SpringDoc API documentation | Pending | None |
| 2 - User profile service and PostgreSQL | In progress | Service/tests and PostgreSQL startup, Flyway migration, and health check verified; restart persistence and live Gateway/JWT checks remain. |
| 3 - Selective OpenFeign integration | Pending decision | Phase 0 |
| 4 - Kafka event integration | Pending | Phase 0 |
| 5 - Email notification service | Pending | Phases 0, 4; Phase 2 if selected |
| 6 - Kubernetes deployment | Pending | Approved application phases |
| 7 - Final regression and documentation | Pending | Implemented phases |

## 6. Decisions and constraints

| Topic | Current direction | Status |
|---|---|---|
| Authentication and roles | Keycloak remains the identity provider and authority for credentials and realm roles. | Existing design |
| User Service | Store application email, display name, and signed Employee association keyed by Keycloak `sub`; PostgreSQL persists profiles; Keycloak owns credentials and roles. | Approved; implementation in progress |
| Internal domain messaging | Keep Axon Server for commands, events, queries, and the borrowing/return Saga. | Existing design |
| Kafka | Use only for selected downstream integration/streaming events; do not replace Axon Saga messaging. | Requires event-scope decision |
| Notifications | Preserve the owner-scoped in-app inbox; treat email as an additional channel. | Existing inbox; email pending |
| OpenFeign | Add only when a specific synchronous service-to-service REST use case is approved. | Requires confirmation |
| Guava | Do not add solely for parity; add only for a demonstrated use case. | Deferred |
| Kubernetes | Choose deployment target and stateful-service hosting before authoring manifests. | Requires confirmation |

## 7. Verification and plan maintenance

- Run the smallest relevant service tests after each implementation slice;
  run cross-service and infrastructure checks for cross-service changes.
- Validate the exact behavior and delivery guarantees, not only compilation.
- Mark checklist items complete only after their outcomes are verified.
- Update phase status and progress notes with actual commands/results,
  material decisions, and blockers. Keep unresolved decisions and unverified
  work unchecked.
- Preserve existing local work and do not create commits unless explicitly
  requested.
