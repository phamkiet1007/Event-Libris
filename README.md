# Event-Libris

## Local configuration

The services have local-development defaults and can be overridden with
environment variables. Book, Employee, and Borrowing use separate H2
in-memory databases by default; their read-model data is temporary. To use a
different JDBC database, provide its URL and credentials and add the matching
JDBC driver dependency.

| Variable | Default | Used by |
|---|---|---|
| `BOOK_SERVER_PORT` | `9001` | Book service |
| `EMPLOYEE_SERVER_PORT` | `9002` | Employee service |
| `BORROWING_SERVER_PORT` | `9003` | Borrowing service |
| `DISCOVERY_SERVER_PORT` | `8761` | Eureka discovery server |
| `API_GATEWAY_PORT` | `8080` | API Gateway |
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` | Book, Employee, Borrowing, and Gateway |
| `AXON_SERVER_SERVERS` | `localhost:8124` | Book, Employee, and Borrowing |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/event-libris` | JWT issuer validation |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8081/realms/event-libris/protocol/openid-connect/certs` | JWT signature verification |
| `KEYCLOAK_API_AUDIENCE` | `event-libris-api` | Required JWT audience |
| `BOOK_SERVICE_URI` | `lb://bookservice` | Gateway Book route |
| `EMPLOYEE_SERVICE_URI` | `lb://employeeservice` | Gateway Employee route |
| `BORROWING_SERVICE_URI` | `lb://borrowingservice` | Gateway Borrowing route |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Gateway rate limiter |
| `GATEWAY_RATE_LIMIT_REPLENISH_RATE` | `10` requests/second | Per-client-IP Gateway limit |
| `GATEWAY_RATE_LIMIT_BURST_CAPACITY` | `20` requests | Per-client-IP Gateway burst |
| `BOOK_DATASOURCE_URL` | `jdbc:h2:mem:bookDB` | Book service |
| `BOOK_DATASOURCE_USERNAME` / `BOOK_DATASOURCE_PASSWORD` | `sa` / empty | Book service |
| `EMPLOYEE_DATASOURCE_URL` | `jdbc:h2:mem:employeeDB` | Employee service |
| `EMPLOYEE_DATASOURCE_USERNAME` / `EMPLOYEE_DATASOURCE_PASSWORD` | `sa` / empty | Employee service |
| `BORROWING_DATASOURCE_URL` | `jdbc:h2:mem:borrowingDB` | Borrowing service |
| `BORROWING_DATASOURCE_USERNAME` / `BORROWING_DATASOURCE_PASSWORD` | `sa` / empty | Borrowing service |
| `BOOK_JPA_DDL_AUTO` / `EMPLOYEE_JPA_DDL_AUTO` | `update` | Book and Employee |
| `BORROWING_JPA_DDL_AUTO` / `BORROWING_H2_CONSOLE_ENABLED` | `update` / `true` | Borrowing service |
| `BOOK_H2_CONSOLE_ENABLED` / `EMPLOYEE_H2_CONSOLE_ENABLED` | `true` | Book and Employee |

For deployments, set database credentials outside source control and disable
the H2 console. The defaults are for local learning only.

The Gateway exposes the Book API at `/api/v1/books`, the Employee API at
`/api/v1/employees`, the Borrowing API at `/api/v1/borrowings`, and the
notification inbox at `/api/v1/notifications`; it discovers service instances
through Eureka. Start Axon Server before Book, Employee, and Borrowing; start
Discovery and Redis before the Gateway and downstream services. Redis backs a
token-bucket rate limit for all API routes: 10
requests/second, burst up to 20, one token per request, keyed by the client's
remote IP. Requests exceeding the limit receive HTTP 429.
Configure the limit variables for the deployment; when running behind a
reverse proxy, ensure the Gateway's remote address represents the intended
client identity before relying on per-client limits.

Borrowing requests return HTTP 202 with a borrowing ID because eligibility
checks and book reservation run asynchronously as a Saga. Poll
`GET /api/v1/borrowings/{id}` for `PENDING`, `BORROWED`, `REJECTED`,
`RETURN_PENDING`, or `RETURNED`, including a rejection reason; only an
existing Employee whose `isDisciplined` value is `true` is eligible. Return a
borrowed book with
`POST /api/v1/borrowings/{id}/return`; the book is released and the borrowing
eventually becomes `RETURNED`.

All API routes require a signed Keycloak access token with the configured
issuer and `event-libris-api` audience. The services verify tokens themselves
as well as at the Gateway, so calling a service port directly does not bypass
authorization. Configure the Keycloak realm to issue realm roles in
`realm_access.roles`: `USER` can read Books and access only their own
Borrowings; `ADMIN` can manage Books and Employees and access Borrowings for
any Employee. Give ordinary users an `employeeId` access-token claim mapped to
their Employee record. For a `USER`, Borrowing creation always uses that claim;
the submitted `employeeId`, if present, must match. An `ADMIN` can provide an
`employeeId` to create a borrowing on behalf of an Employee.

When running services without Compose, create the `event-libris` realm and
`USER`/`ADMIN` realm roles;
configure the login client's audience mapper to add `event-libris-api` to the
access-token `aud` claim, and map the user's `employeeId` attribute into the
access token. Set the three `KEYCLOAK_*` variables when using a non-default
issuer or audience. No Keycloak credentials or signing keys belong in this
repository. Live validation was verified with a temporary Keycloak realm:
correctly signed tokens with the configured issuer and audience passed
authentication, while a wrong issuer, wrong audience, or modified signature
was rejected. The Compose stack imports the realm and applies the admin-only
`employeeId` user-profile field automatically. Automated tests also use
mock-decoded JWTs for isolated authorization coverage.

The distributed flow was smoke-tested with Axon Server, Book, Employee, and
Borrowing running: an eligible employee borrowed an available book, attempts
to borrow that same unavailable book and attempts by an ineligible employee
were rejected, and returning the book restored its availability.

## In-app borrowing notifications

The Borrowing service records an in-app notification when a borrowing is
approved, rejected, or returned. `GET /api/v1/notifications` returns the
authenticated employee's inbox, newest first; `PATCH /api/v1/notifications/{notificationId}/read`
marks one of that employee's notifications as read. Both endpoints are available through the Gateway and
require a `USER` or `ADMIN` token with an `employeeId` claim. Requests for
another employee's notification return 404. Notification IDs are stable per
borrowing and event type, so event replay does not create duplicates. Like the
Borrowing read model, inbox data uses the configured Borrowing datasource and
the default in-memory H2 database is temporary.

## Local Compose stack

Docker Compose starts the services and infrastructure needed for the
implemented flows:

| Component | Host port(s) | Purpose |
|---|---:|---|
| API Gateway | 8080 | Public API routes and rate limiting |
| Keycloak | 8081 | Realm, users, roles, and JWT issuance |
| Book service | 9001 | Book API |
| Employee service | 9002 | Employee API |
| Borrowing service | 9003 | Borrowing and notification APIs |
| Discovery (Eureka) | 18761 | Service registration |
| Axon Server | 18024 HTTP, 18124 gRPC | Event store and message routing |
| Redis | 6380 | Gateway rate-limit buckets |

The three domain services use file-backed H2 databases in named Docker volumes.
Axon Server runs in standalone mode and initializes the `default` context used
by the services. Kafka and a separate database server are not required for the
current scope.

Copy `.env.example` to `.env`, replace the Keycloak admin password with a
strong local value, then run these commands from the repository root:

```powershell
Copy-Item .env.example .env
docker compose --env-file .env config --quiet
docker compose --env-file .env up --build -d
docker compose --env-file .env ps
docker compose --env-file .env logs -f
```

The realm is imported at startup, and a one-shot initializer configures the
`employeeId` profile attribute. Wait until the services report healthy before
using the APIs. Stop the stack with:

```powershell
docker compose --env-file .env down
```

`down` retains named data volumes. To intentionally reset the local environment
and delete persisted Keycloak, Axon, and H2 data, run:

```powershell
docker compose --env-file .env down --volumes
```

`.env` is ignored by Git; keep real credentials there and do not commit them.

PowerShell example:

```powershell
$env:AXON_SERVER_SERVERS = "localhost:8124"
$env:EUREKA_SERVER_URL = "http://localhost:8761/eureka/"
$env:BOOK_SERVER_PORT = "9001"
```

## Build and tests

Each service is an independent Maven project. Install Common before testing the
services that depend on it:

```powershell
cd commonservice
.\mvnw.cmd clean install
cd ..\bookservice
.\mvnw.cmd clean test
cd ..\employeeservice
.\mvnw.cmd clean test
cd ..\discoveryserver
.\mvnw.cmd clean test
cd ..\api-gateway
.\mvnw.cmd clean test
cd ..\borrowingservice
.\mvnw.cmd clean test
```

Book and Employee API integration tests exercise HTTP routing, validation,
command mapping, and not-found responses with Axon gateways mocked; aggregate
and projection tests cover domain behavior separately. Live event-store
integration requires a running Axon Server. Gateway routing tests use a local
stub backend and mock Redis rate-limit decisions, so they do not require
Eureka or Redis. Security tests use mock-decoded JWTs to verify role checks,
Borrowing ownership, and authorization-header forwarding. Live signature,
issuer, and audience validation was checked with a temporary Keycloak realm;
the Compose Keycloak realm and user profile are provisioned as described above.
Borrowing and notification event delivery require Axon Server, Book, and
Employee services; the public borrowing API reports acceptance before the
distributed Saga reaches its final state. The Compose setup and end-to-end
smoke checks are documented above.