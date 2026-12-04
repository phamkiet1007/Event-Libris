# Event-Libris

## Local configuration

The services have local-development defaults and can be overridden with
environment variables. Book and Employee use separate H2 in-memory databases
by default; their data is temporary. To use a different JDBC database, provide
its URL and credentials and add the matching JDBC driver dependency.

| Variable | Default | Used by |
|---|---|---|
| `BOOK_SERVER_PORT` | `9001` | Book service |
| `EMPLOYEE_SERVER_PORT` | `9002` | Employee service |
| `DISCOVERY_SERVER_PORT` | `8761` | Eureka discovery server |
| `API_GATEWAY_PORT` | `8080` | API Gateway |
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` | Book, Employee, and Gateway |
| `AXON_SERVER_SERVERS` | `localhost:8124` | Book and Employee |
| `BOOK_SERVICE_URI` | `lb://bookservice` | Gateway Book route |
| `EMPLOYEE_SERVICE_URI` | `lb://employeeservice` | Gateway Employee route |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Gateway rate limiter |
| `GATEWAY_RATE_LIMIT_REPLENISH_RATE` | `10` requests/second | Per-client-IP Gateway limit |
| `GATEWAY_RATE_LIMIT_BURST_CAPACITY` | `20` requests | Per-client-IP Gateway burst |
| `BOOK_DATASOURCE_URL` | `jdbc:h2:mem:bookDB` | Book service |
| `BOOK_DATASOURCE_USERNAME` / `BOOK_DATASOURCE_PASSWORD` | `sa` / empty | Book service |
| `EMPLOYEE_DATASOURCE_URL` | `jdbc:h2:mem:employeeDB` | Employee service |
| `EMPLOYEE_DATASOURCE_USERNAME` / `EMPLOYEE_DATASOURCE_PASSWORD` | `sa` / empty | Employee service |
| `BOOK_JPA_DDL_AUTO` / `EMPLOYEE_JPA_DDL_AUTO` | `update` | Book and Employee |
| `BOOK_H2_CONSOLE_ENABLED` / `EMPLOYEE_H2_CONSOLE_ENABLED` | `true` | Book and Employee |

For deployments, set database credentials outside source control and disable
the H2 console. The defaults are for local learning only.

The Gateway exposes the Book API at `/api/v1/books` and the Employee API at
`/api/v1/employees`; it discovers service instances through Eureka. Start
Discovery and Redis before the Gateway and downstream services. Redis backs a
token-bucket rate limit for both API routes: 10 requests/second, burst up to
20, one token per request, keyed by the client's remote IP. Requests exceeding
the limit receive HTTP 429. Configure the limit variables for the deployment;
when running behind a reverse proxy, ensure the Gateway's remote address
represents the intended client identity before relying on per-client limits.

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
```

Book and Employee API integration tests exercise HTTP routing, validation,
command mapping, and not-found responses with Axon gateways mocked; aggregate
and projection tests cover domain behavior separately. Live event-store
integration requires a running Axon Server. Gateway routing tests use a local
stub backend and mock Redis rate-limit decisions, so they do not require
Eureka or Redis.