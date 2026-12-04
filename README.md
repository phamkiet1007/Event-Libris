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
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` | Book and Employee |
| `AXON_SERVER_SERVERS` | `localhost:8124` | Book and Employee |
| `BOOK_DATASOURCE_URL` | `jdbc:h2:mem:bookDB` | Book service |
| `BOOK_DATASOURCE_USERNAME` / `BOOK_DATASOURCE_PASSWORD` | `sa` / empty | Book service |
| `EMPLOYEE_DATASOURCE_URL` | `jdbc:h2:mem:employeeDB` | Employee service |
| `EMPLOYEE_DATASOURCE_USERNAME` / `EMPLOYEE_DATASOURCE_PASSWORD` | `sa` / empty | Employee service |
| `BOOK_JPA_DDL_AUTO` / `EMPLOYEE_JPA_DDL_AUTO` | `update` | Book and Employee |
| `BOOK_H2_CONSOLE_ENABLED` / `EMPLOYEE_H2_CONSOLE_ENABLED` | `true` | Book and Employee |

For deployments, set database credentials outside source control and disable
the H2 console. The defaults are for local learning only.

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
```

Book and Employee API integration tests exercise HTTP routing, validation,
command mapping, and not-found responses with Axon gateways mocked; aggregate
and projection tests cover domain behavior separately. Live event-store
integration requires a running Axon Server.