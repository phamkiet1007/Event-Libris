# Event-Libris

Event-Libris is a Java 21 learning project that implements a library system
with Spring Boot microservices, CQRS/Event Sourcing, and an asynchronous
borrowing Saga. Users can browse books, borrow an available book, follow the
borrowing status, and receive in-app notifications when a borrowing is
approved, rejected, or returned. Users can also opt in to email for borrowing
approval and return.

## How the system fits together

| Service | Responsibility |
|---|---|
| `api-gateway` | Public API entry point, JWT authorization, routing, and rate limiting |
| `bookservice` | Book commands, event-sourced state, and read API |
| `employeeservice` | Employee commands, event-sourced state, and read API |
| `borrowingservice` | Borrowing and return Sagas, status queries, and notification inbox |
| `userservice` | Keycloak-linked user profiles and email consent persisted in PostgreSQL |
| `notificationworker` | Optional borrowing email delivery, retry, and dead letters |
| `commonservice` | Shared Axon messages and common API error handling |
| `discoveryserver` | Eureka service registry |
| Keycloak | Login, access tokens, realm roles, and employee identity |
| Axon Server | Event storage and command, query, and event messaging |
| Redis | API Gateway request-rate-limit buckets |
| H2 | Book, Employee, and Borrowing read-model databases |
| PostgreSQL | Persistent user profiles and email delivery ledger |
| Kafka and ZooKeeper | Downstream borrowing lifecycle topics |
| Mailpit | Optional local SMTP capture and inbox |

```mermaid
flowchart LR
    Client[Client] --> Gateway[API Gateway]
    Gateway --> Book[Book service]
    Gateway --> Employee[Employee service]
    Gateway --> Borrowing[Borrowing service]
    Gateway --> User[User Profile service]
    Gateway --> Discovery[Eureka]
    Gateway --> Redis[(Redis rate limiter)]

    Book --> Axon[Axon Server]
    Employee --> Axon
    Borrowing --> Axon
    Book --> BookDB[(H2 read model)]
    Employee --> EmployeeDB[(H2 read model)]
    Borrowing --> BorrowingDB[(H2 read model and inbox)]
    User --> UserDB[(PostgreSQL profiles)]
    Borrowing --> Kafka[Kafka]
    Kafka --> MailWorker[Email worker]
    MailWorker --> User
    MailWorker --> DeliveryDB[(PostgreSQL delivery ledger)]
    MailWorker --> SMTP[SMTP relay or Mailpit]

    Keycloak[Keycloak] -. issues JWT .-> Client
    Gateway -. validates JWT .-> Keycloak
```

### Main capabilities

- Manage Books and Employees with event-sourced commands and queryable read
  models.
- Route requests through a Gateway that discovers services with Eureka and
  applies a Redis-backed rate limit.
- Borrow and return books through an asynchronous Saga. It checks Employee
  eligibility, reserves available Books, rejects invalid requests, and
  compensates failed reservations.
- Protect APIs with Keycloak-issued JWTs and `USER`/`ADMIN` roles. Users can
  access only their own borrowing records and notifications.
- Store application profile details separately from Keycloak identity.
  Keycloak remains responsible for login, credentials, and realm roles.
- Deliver in-app notifications for borrowing approval, rejection, and return.
- Publish approval and return events to Kafka and deliver opted-in email
  through a separate consumer.

### Technology at a glance

| Area | Technologies |
|---|---|
| Language and framework | Java 21, Spring Boot 3.5.16, Spring Cloud 2025.0.3 |
| Event-driven domain | Axon Framework 4.13.2, Axon Server 2025.1.5, CQRS, Event Sourcing, Saga |
| Routing and discovery | Spring Cloud Gateway, Netflix Eureka |
| Identity and API security | Keycloak, Spring Security OAuth2 Resource Server, JWT |
| API documentation | SpringDoc OpenAPI 2.8.17, Swagger UI |
| Persistence | H2, PostgreSQL, Flyway, Redis |
| Local deployment | Docker Compose, k3s via k3d, Kustomize |
| Email integration | Spring Kafka, Spring Mail, FreeMarker, Mailpit |
| Build and tests | Maven, JUnit, Spring Boot Test, embedded Kafka |

Spring Cloud 2025.0 supports Spring Boot 3.5. Open-source support for the
2025.0 release train ended on June 30, 2026. The pinned versions are the
local regression baseline. [Spring Cloud compatibility](https://spring.io/projects/spring-cloud/) ·
[Spring Cloud 2025.0.3 release notes](https://spring.io/blog/2026/06/11/spring-cloud-2025-0-3-aka-northfields-has-been-released/)

The main borrowing flow is:

1. A user submits a borrowing request through the Gateway.
2. The Borrowing service checks employee eligibility and asks the Book service
   to reserve the book.
3. The Saga records `BORROWED` when both steps succeed, or `REJECTED` with a
   reason when they do not. If completion fails after reservation, it releases
   the book as compensation.
4. Returning a book releases it and eventually changes the borrowing status to
   `RETURNED`.
5. Borrowing events create owner-scoped notifications in the Borrowing inbox.
   A separate Axon tracking processor publishes approvals and returns to Kafka
   for the email worker.

These steps are asynchronous across services. A successful `POST` response
means the request was accepted, not that the Saga has finished; poll the
borrowing detail endpoint for its final status.

## Repository layout

```text
api-gateway/       Gateway routes, security, and routing tests
bookservice/       Book commands, events, projections, API, and tests
borrowingservice/  Borrowing and return Sagas, inbox, API, and tests
userservice/       Keycloak-linked user profiles, email consent, API, and tests
notificationworker/ Kafka consumer, SMTP delivery, templates, and tests
commonservice/     Shared messages and common error handling
discoveryserver/   Eureka server
employeeservice/   Employee commands, events, projections, API, and tests
keycloak/          Realm import and user-profile configuration
k8s/               Local Kubernetes resources, settings, and image import
kustomization.yaml Kubernetes deployment entry point
Dockerfile         Builds an individual service image
docker-compose.yml Local development stack
IMPLEMENTATION_PLAN.md
                   Development phases and verification history
```

Each service is a separate Maven project; there is no root Maven aggregator.

## Run locally with Docker Compose

### Prerequisites

- Docker Desktop with Docker Compose
- Available ports: `8025`, `8080`, `8081`, `9001`–`9004`, `9092`,
  `5433`, `6380`, `18024`, `18124`, and `18761`

On Windows, start Docker Desktop and double-click `Run-Event-Libris.cmd`.
The launcher creates `.env` with random local credentials and enables
Swagger UI on the first run. It reuses an existing `.env`, starts the
email profile, and waits for Compose readiness. For a manually prepared
`.env`, set the Keycloak and PostgreSQL passwords and
`NOTIFICATION_LOOKUP_TOKEN` before running the launcher.

From PowerShell, use the same launcher to start, inspect, or stop the stack:

```powershell
.\Run-Event-Libris.cmd
.\Run-Event-Libris.cmd status
.\Run-Event-Libris.cmd stop
```

Compose groups the services under `event-libris-local` in Docker Desktop
on every run. To start the same stack manually with an existing `.env`, use
`docker compose --env-file .env --profile email up --build --wait`.
Use `docker compose --env-file .env --profile email logs -f` to follow logs.

### Reuse the local stack

For day-to-day work, keep using the same `event-libris-local` Compose
project when switching branches or models. Run `.\Run-Event-Libris.cmd
status` to see what is already running. A healthy service can be reused
while its code and configuration are current. The root repository
instructions define when isolated test stacks are appropriate.
[Docker workflow for coding agents](AGENTS.md#local-docker-workflow)

| Task | What to start |
|---|---|
| Full demo, including email | `.\Run-Event-Libris.cmd` |
| Application APIs and Kafka | `docker compose --env-file .env up --build --wait` |
| Work on the Book API directly | `docker compose --env-file .env up --build --wait bookservice` |

Compose starts the selected services and their declared dependencies.
Use `--build` when the corresponding service code has changed. In the
full stack, `keycloak-profile` is a setup job. `Exited (0)` means it
completed successfully. The `email` profile adds `notificationworker`
and `mailpit`. The worker uses PostgreSQL and the User Service to track
delivery and find opted-in recipients. Mailpit captures email locally.
The stack uses its own Axon Server and Redis, so the Windows Axon JAR and
standalone Redis on port 6379 are optional for other projects.

| Component | Address | Purpose |
|---|---|---|
| API Gateway | `http://localhost:8080` | Use this address for the application APIs |
| Keycloak | `http://localhost:8081` | Identity provider and admin console |
| Book service | `http://localhost:9001` | Book API; protected when called directly |
| Employee service | `http://localhost:9002` | Employee API; protected when called directly |
| Borrowing service | `http://localhost:9003` | Borrowing and notification APIs; protected directly |
| User service | `http://localhost:9004` | Current user's profile API; protected directly |
| User profile database | `localhost:5433` | PostgreSQL profile storage |
| Eureka | `http://localhost:18761` | Service registry dashboard |
| Axon Server | `http://localhost:18024` and `localhost:18124` (gRPC) | Event store and Axon administration |
| Kafka | `localhost:9092` | Downstream event broker |
| Mailpit | `http://localhost:8025` | Local email inbox |
| Redis | `localhost:6380` | Gateway rate-limiter storage |

Compose imports the `event-libris` Keycloak realm and configures the
`employeeId` user-profile field automatically. The realm defines `USER` and
`ADMIN` roles and the `event-libris-api` token audience. It does not include
pre-created application users or a front-end. Create users and assign their
realm roles in Keycloak; a `USER` must have an `employeeId` attribute matching
an existing Employee. The Keycloak administrator account is for managing
Keycloak, not automatically an Event-Libris `ADMIN` API account.

For a first API smoke test, create a local-only Keycloak client that can issue
tokens for terminal testing, and configure its access tokens to include the
`event-libris-api` audience and the `employeeId` user attribute. Create an
application user and assign it the `ADMIN` realm role to create Books and
Employees. New Employees start with `isDisciplined: false`; update the Employee
to `true` before borrowing. Then create a `USER` account, assign the `USER`
role, and set its `employeeId` attribute to the Employee ID. Do not enable
password-based token grants for production clients.

All API requests need an access token issued for the `event-libris` realm with
the `event-libris-api` audience. The Gateway and each domain service validate
the token. `USER` can read Books and access only their own Borrowings and
notifications. `ADMIN` can manage Books and Employees and access Borrowings
for any Employee. To call the API from a terminal, provide a token obtained
through an OIDC client configured for your application:

```powershell
$headers = @{ Authorization = "Bearer <access-token>" }
Invoke-RestMethod -Headers $headers -Uri "http://localhost:8080/api/v1/books"
```

The Gateway rate-limits API routes to 10 requests/second with a burst of 20
requests per client IP; excess requests receive HTTP 429. When running behind
a reverse proxy, configure the Gateway so its remote address represents the
intended client before relying on per-client limits.

The stack runs Axon Server `2025.1.5` in Docker. The domain services connect
to `axonserver:8124` over the Compose network. The published ports
`18024` and `18124` can coexist with a Windows JAR using `8024` and
`8124`. Compose uses its own named volumes. An existing Windows CLI
event store or older Compose project needs a separate data migration to
populate this stack.

The launcher’s `stop` action preserves containers and data. To remove the
current containers and network while preserving named volumes, run
`docker compose --env-file .env --profile email down`. Keep `.env` local.
It is ignored by Git and contains the credentials for the existing stack.

## Run locally on Kubernetes

The Kubernetes deployment targets a single-node k3s cluster managed by k3d
on Docker Desktop. It runs the Spring services, Axon Server, ZooKeeper,
Kafka, Keycloak, PostgreSQL, Redis, and Mailpit in the `event-libris`
namespace. The containers and persistent volumes belong to the Kubernetes
cluster and start with fresh data. The Compose workflow above remains the
default for day-to-day development.

### Deploy

Use Docker in Linux-container mode with at least 8 GB of available memory,
k3d v5.8.3, and kubectl 1.35 or 1.36. From the repository root in PowerShell,
create a local cluster and use a dedicated kubeconfig in each terminal:

```powershell
k3d cluster create event-libris --api-port 127.0.0.1:16443 --kubeconfig-update-default=false --kubeconfig-switch-context=false --image rancher/k3s:v1.35.2-k3s1 --k3s-arg '--disable=traefik,servicelb@server:0' --wait
$env:KUBECONFIG = (k3d kubeconfig write event-libris)
kubectl get nodes
```

If the cluster already exists, reuse it and run the kubeconfig and node
checks above.

Build the application images with the existing Compose configuration, then
import them into the cluster. This step needs the local Compose `.env` for
configuration parsing. See the Compose setup above if it has yet to be created.

```powershell
docker compose --env-file .env --profile email build
.\k8s\Import-ApplicationImages.ps1
```

The import script uses Docker API 1.48 or later to export a platform-specific
archive and loads it into the k3d node's containerd image store.

For the initial deployment, copy `k8s/secrets.env.example` to the Git-ignored
`.env.k8s` and replace the placeholders with local credentials. Create the
secret before deploying. Reuse the existing Secret when updating a cluster.

```powershell
kubectl apply -f k8s/namespace.yaml
kubectl -n event-libris create secret generic event-libris-secrets --from-env-file=.env.k8s
kubectl apply --dry-run=server -k .
kubectl apply -k .
kubectl -n event-libris wait --for=condition=Available deployment --all --timeout=10m
kubectl -n event-libris wait --for=condition=Complete job/keycloak-profile job/kafka-topics --timeout=10m
```

The Keycloak job configures the realm's `employeeId` field and the Kafka job
creates the borrowing, return, and dead-letter topics. Wait for both jobs
before creating users or exercising the borrowing flow. Spring Actuator
probes gate service endpoints, Flyway retries database connections, and
the cluster restarts failed processes during initial startup. Allow Eureka
and the Gateway to refresh their caches if the first authenticated API
request returns HTTP 503 while the stack is starting.

### Access and inspect

Run each port-forward in a separate terminal using the same kubeconfig. The
Gateway uses port 8080, matching the imported client's redirect URL. Free the
port first if the Compose Gateway is running. Keycloak issues tokens for
`http://localhost:18081/realms/event-libris`; keep that host and port when
requesting a token. The services retrieve signing keys over Kubernetes DNS.

```powershell
kubectl -n event-libris port-forward service/api-gateway 8080:8080
kubectl -n event-libris port-forward service/keycloak 18081:8080
kubectl -n event-libris port-forward service/mailpit 18025:8025
```

Use the same account setup and API calls as the Compose workflow, with the
Keycloak console on port 18081. Mailpit captures opted-in mail locally on
port 18025. Kubernetes Services use ClusterIP and port-forward binds to the
local machine.

```powershell
kubectl -n event-libris get pods,services,pvc,jobs
kubectl -n event-libris logs deployment/borrowingservice
kubectl -n event-libris logs job/keycloak-profile
```

### Update or stop

Apply manifest or settings changes with `kubectl apply -k .`. After changing
an application image, rebuild and import it as above, then run
`kubectl -n event-libris rollout restart deployment/<service>` and
`kubectl -n event-libris rollout status deployment/<service>`. For changes
to a bootstrap job or its ConfigMap, delete the affected completed job with
`kubectl -n event-libris delete job <job>` before reapplying. Realm import
initializes a fresh Keycloak database; update an existing realm through
Keycloak administration.

Stop and restart the cluster with `k3d cluster stop event-libris` and
`k3d cluster start event-libris` to retain its volumes. When intentionally
discarding the local cluster and its data, run
`k3d cluster delete event-libris`. This single-node setup uses local-path
storage, development Keycloak and Axon settings, and plaintext internal
connections. Production needs managed credentials, TLS, durable storage,
and a deployment and backup plan for each stateful service.

## API overview

All paths below are served through the Gateway at `http://localhost:8080`.
Requests require a valid access token; the role column describes the required
application role.

| Method | Path | Role | What it does |
|---|---|---|---|
| `GET` | `/api/v1/books` | `USER` or `ADMIN` | List books |
| `GET` | `/api/v1/books/{bookId}` | `USER` or `ADMIN` | Get a book |
| `POST` | `/api/v1/books` | `ADMIN` | Create a book |
| `PUT` | `/api/v1/books/{bookId}` | `ADMIN` | Update a book |
| `DELETE` | `/api/v1/books/{bookId}` | `ADMIN` | Delete a book |
| `GET` | `/api/v1/employees` | `ADMIN` | List employees |
| `GET` | `/api/v1/employees/{employeeId}` | `ADMIN` | Get an employee |
| `POST` | `/api/v1/employees` | `ADMIN` | Create an employee |
| `PUT` | `/api/v1/employees/{employeeId}` | `ADMIN` | Update an employee |
| `DELETE` | `/api/v1/employees/{employeeId}` | `ADMIN` | Delete an employee |
| `GET` | `/api/v1/borrowings` | `USER` or `ADMIN` | List own borrowings, or all as `ADMIN` |
| `GET` | `/api/v1/borrowings/{borrowingId}` | `USER` or `ADMIN` | Get an owned borrowing, or any as `ADMIN` |
| `POST` | `/api/v1/borrowings` | `USER` or `ADMIN` | Submit a borrowing request |
| `POST` | `/api/v1/borrowings/{borrowingId}/return` | `USER` or `ADMIN` | Request a book return |
| `GET` | `/api/v1/notifications` | `USER` or `ADMIN` | Read the caller's notification inbox |
| `PATCH` | `/api/v1/notifications/{notificationId}/read` | `USER` or `ADMIN` | Mark an owned notification as read |
| `GET` | `/api/v1/users/me` | `USER` or `ADMIN` | Get the caller's profile |
| `PUT` | `/api/v1/users/me` | `USER` or `ADMIN` | Create or update the caller's profile |

The User Service keys profiles by the validated token's `sub` claim. The
`employeeId` returned in the profile is taken from the signed token, not from
the request body; it assumes the Keycloak user attribute is configured
correctly. Keycloak remains the source of login credentials and roles.
The profile email can receive borrowing notifications once it matches the
verified Keycloak email and the user enables email delivery.
[Email notifications](#email-notifications)

Create or update the current user's profile:

```json
{
  "email": "reader@example.com",
  "displayName": "Library Reader"
}
```

### Example request bodies

Create a book:

```json
{
  "name": "The Hobbit",
  "author": "J. R. R. Tolkien"
}
```

Create an employee. New employees start as ineligible to borrow:

```json
{
  "firstName": "Sam",
  "lastName": "Reader",
  "kin": "example"
}
```

Set employee details and borrowing eligibility with the Employee update
endpoint:

```json
{
  "firstName": "Sam",
  "lastName": "Reader",
  "kin": "example",
  "isDisciplined": true
}
```

Borrow a book as a `USER`; the employee ID comes from the signed token:

```json
{
  "bookId": "<book-id>"
}
```

An `ADMIN` must also include `"employeeId": "<employee-id>"` when submitting
a borrowing on behalf of an employee. The API responds with HTTP 202 and a
borrowing ID. Use `GET /api/v1/borrowings/{borrowingId}` to follow its status:
`PENDING`, `BORROWED`, `REJECTED`, `RETURN_PENDING`, or `RETURNED`.

The notification inbox includes borrowing approval, rejection, and return
events. Notification IDs are stable per borrowing and event type, so replayed
events do not create duplicate inbox entries. A notification belonging to
another employee is hidden and returns HTTP 404.

## Configuration notes

Compose and Kubernetes use file-backed H2 read models for Book, Employee,
and Borrowing. Each read model runs with a single service replica and its own
volume. PostgreSQL holds the User Service profiles and the worker's delivery
ledger. Flyway applies migrations when these services start. When started
directly with their default settings, Book, Employee, Borrowing, and User
use separate in-memory H2 databases. For a different database, set the
service's datasource variables and add the matching JDBC driver and
migration support.

The PostgreSQL volume is separate from any prior MySQL data volume. Switching
from an earlier MySQL-backed setup does not migrate profile records
automatically; keep the old volume intact and export/import its data
deliberately if it contains profiles that need to be retained.

Common settings are configurable through environment variables:

| Variable | Default | Used for |
|---|---|---|
| `BOOK_SERVER_PORT` / `EMPLOYEE_SERVER_PORT` / `BORROWING_SERVER_PORT` | `9001` / `9002` / `9003` | Domain service ports |
| `USER_SERVER_PORT` / `USER_DATASOURCE_URL` | `9004` / H2 in-memory by default | User Service port and database |
| `USER_DB_NAME` / `USER_DB_USER` / `USER_DB_PASSWORD` | Values in `.env.example` | Local Compose PostgreSQL database |
| `USER_HOST_PORT` / `USER_DB_HOST_PORT` | `9004` / `5433` | User Service and local PostgreSQL host ports |
| `API_GATEWAY_PORT` / `DISCOVERY_SERVER_PORT` | `8080` / `8761` | Gateway and Eureka ports |
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` | Service registration and discovery |
| `AXON_SERVER_SERVERS` | `localhost:8124` | Axon Server gRPC address |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/event-libris` | JWT issuer validation |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8081/realms/event-libris/protocol/openid-connect/certs` | JWT signature verification |
| `KEYCLOAK_API_AUDIENCE` | `event-libris-api` | Required access-token audience |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Gateway rate limiter |
| `API_DOCS_ENABLED` | `false` | Local Swagger UI and OpenAPI access |
| `NOTIFICATION_LOOKUP_TOKEN` | Empty | Shared secret for the worker's internal recipient lookup |

Service-specific datasource, JPA, and H2-console variables are documented in
the service `application.properties` files. H2 consoles are for local
development only; disable them and use deployment-managed credentials outside
local development.

## Build and tests

From the repository root in PowerShell, use a Java 21 JDK and Maven
(the container build uses Maven 3.9.11). Install `commonservice` first so
the domain services can resolve the shared library.

```powershell
mvn -B -ntp -f commonservice/pom.xml clean install
if ($LASTEXITCODE -ne 0) { throw "commonservice install failed" }

foreach ($service in @("bookservice", "employeeservice", "borrowingservice", "userservice", "api-gateway", "discoveryserver", "notificationworker")) {
    mvn -B -ntp -f "$service/pom.xml" clean test
    if ($LASTEXITCODE -ne 0) { throw "$service tests failed" }
}
```

Book and Employee API tests use mocked Axon gateways; User Service API tests
use an isolated H2 database and test JWT authentication. Unit tests cover
aggregates, Sagas, and projections separately. Gateway routing tests use a
local stub backend. Borrowing and email integration tests use embedded Kafka
to cover publishing recovery, replay, SMTP retries, and dead-letter outcomes.
Run live borrowing, return, and notification checks with the Compose email
profile or the Kubernetes deployment. [Verification history](IMPLEMENTATION_PLAN.md)

## Local API documentation

Set `API_DOCS_ENABLED=true` in your local Compose `.env` and apply the
configuration with the launcher or the Compose command for your active
profile. For Kubernetes, set it in `k8s/settings.env` and apply with
`kubectl apply -k .`. For standalone services, set the variable in each
process.

| API | Swagger UI | OpenAPI JSON through the Gateway |
| --- | --- | --- |
| All documented APIs | http://localhost:8080/swagger-ui.html | Select an API from the menu |
| Books | http://localhost:9001/swagger-ui.html | http://localhost:8080/openapi/books |
| Employees | http://localhost:9002/swagger-ui.html | http://localhost:8080/openapi/employees |
| Borrowings and notifications | http://localhost:9003/swagger-ui.html | http://localhost:8080/openapi/borrowings |
| User profile | http://localhost:9004/swagger-ui.html | http://localhost:8080/openapi/users |

The direct services also serve JSON at `/v3/api-docs`. Documentation is
public when enabled and disabled by default. Keep `API_DOCS_ENABLED=false`
in deployed environments. To call an API using **Try it out**, enter a valid
Keycloak access token in **Authorize**. The API enforces its existing roles
and ownership checks. Borrow and return requests respond with HTTP 202.
Use `GET /api/v1/borrowings/{borrowingId}` to track the result once the
borrowing appears in the read model.

## Kafka borrowing events

The local Compose stack starts Kafka and ZooKeeper and provisions
`book-borrowed-topic` and `book-returned-topic`. Compose enables the
Borrowing Service bridge by default. Set `BORROWING_KAFKA_ENABLED=false`
to pause it. When running Borrowing Service outside Compose, set
`BORROWING_KAFKA_ENABLED=true` and `KAFKA_BOOTSTRAP_SERVERS` to enable it
against a broker with both topics provisioned. Host clients use
`localhost:9092` by default (override with `KAFKA_HOST_PORT`), and
Compose clients use `kafka:29092`.

| Axon source event | Kafka topic | JSON `eventType` |
| --- | --- | --- |
| `BorrowingApprovedEvent` | `book-borrowed-topic` | `BookBorrowedEvent` |
| `BorrowingReturnedEvent` | `book-returned-topic` | `BookReturnedEvent` |

Messages use the borrowing ID as the Kafka key. The v1 JSON envelope
contains `schemaVersion` (integer `1`), `eventId` (the stable Axon event ID),
`eventType`, `occurredAt` (UTC ISO 8601 timestamp), `borrowingId`,
`employeeId`, and `bookId`. There are no Java type headers. Consumers
should ignore additive fields in v1, handle unknown schema versions
explicitly, and deduplicate using `eventId`. Kafka offsets are scoped to
individual topics and cannot establish order between borrow and return
records.

Axon runs the borrowing and return Sagas and feeds the in-app inbox.
The `borrowing-kafka` tracking processor reads the committed Axon events
and advances its token only after Kafka acknowledges the publish. A
broker failure holds back this processor while the Saga, read model, and
inbox can continue. Check Borrowing Service logs for processor errors and
the Kafka broker and topic health before troubleshooting lag. Publishing is
at-least-once. A crash after acknowledgement and before the token commit
can produce another record with the same `eventId`. A new or reset
tracking token can also publish historical events.

For local inspection, run:

```powershell
docker compose exec kafka kafka-console-consumer --bootstrap-server kafka:29092 --topic book-borrowed-topic --from-beginning --property print.key=true
```

The local broker uses plaintext listeners and single-replica topics.

## Email notifications

The optional `notificationworker` consumer sends email when a borrowing is
approved or a book is returned. The in-app inbox continues to show approval,
rejection, and return notifications.

Email starts disabled for all profiles. To opt in, send a normal authenticated
`PUT /api/v1/users/me` with `emailNotificationsEnabled: true` in addition to
`email` and `displayName`. The token must have an `employeeId` and its verified
Keycloak email must match the profile email. Use `false` to opt out. Omitting
the flag preserves consent for the same email and employee, while changing
either clears consent unless the request opts in again with matching claims.
The worker sends only if one profile for the employee is eligible at delivery
time and its current consent was active when the event occurred. Missing or
ambiguous recipients are skipped.

For local development, set `NOTIFICATION_LOOKUP_TOKEN` in `.env` to a random
secret shared by User Service and the worker, then start the email profile:

```powershell
docker compose --env-file .env --profile email up --build -d
```

Mailpit captures email locally at `http://localhost:8025`. The worker's
recipient lookup stays on the internal User Service route and the API Gateway
does not forward it. The route denies requests when its token is unset.

The worker records attempts and outcomes in the PostgreSQL
`notifications.email_deliveries` table using the Kafka `eventId` as its
primary key. A known transient SMTP rejection or a failed recipient lookup
gets up to two retries after the first attempt. Permanent failures, exhausted
retries, malformed events, and unconfirmed SMTP outcomes go to
`book-borrowed-topic-dlt` or `book-returned-topic-dlt`. Each dead letter
records the source Kafka coordinates and a reason. A valid event also includes
the v1 envelope. Read the DLT and check SMTP delivery before investigating or
manually redriving unconfirmed messages.

SMTP and PostgreSQL have independent commits. If the worker loses the
connection after an SMTP attempt begins or stops before it can record the
result, it routes that event for review on redelivery. This avoids an
automatic second send at the cost of leaving some deliveries unconfirmed.
Dedupe also applies when Kafka resends an already completed event.

For production, deploy the worker with its own PostgreSQL database or service
account with access to the `notifications` schema. Set
`NOTIFICATION_DATASOURCE_URL`, `NOTIFICATION_DATASOURCE_USERNAME`, and
`NOTIFICATION_DATASOURCE_PASSWORD`. Provision the two event topics and their
DLTs and configure `KAFKA_BOOTSTRAP_SERVERS`. Set
`NOTIFICATION_USER_SERVICE_URL` to a private HTTPS endpoint and supply the same
`NOTIFICATION_LOOKUP_TOKEN` to both services through secret management.
Configure `NOTIFICATION_MAIL_FROM`, `NOTIFICATION_SMTP_HOST`,
`NOTIFICATION_SMTP_PORT`, `NOTIFICATION_SMTP_USERNAME`,
`NOTIFICATION_SMTP_PASSWORD`, `NOTIFICATION_SMTP_AUTH=true`, and
`NOTIFICATION_SMTP_STARTTLS=true` for an authenticated SMTP relay.
