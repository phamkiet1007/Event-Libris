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
`/api/v1/employees`, and the Borrowing API at `/api/v1/borrowings`; it discovers
service instances through Eureka. Start Axon Server before Book, Employee, and
Borrowing; start Discovery and Redis before the Gateway and downstream
services. Redis backs a token-bucket rate limit for all three API routes: 10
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

The distributed flow was smoke-tested with Axon Server, Book, Employee, and
Borrowing running: an eligible employee borrowed an available book, attempts
to borrow that same unavailable book and attempts by an ineligible employee
were rejected, and returning the book restored its availability.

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
Eureka or Redis. Borrowing requires Axon Server, Book, and Employee services;
its public API reports acceptance before the distributed Saga reaches its
final state.