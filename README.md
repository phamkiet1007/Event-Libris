# Event-Libris

![Java 21](https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Axon Framework](https://img.shields.io/badge/Axon_Framework-ED8B00?style=for-the-badge)
![Apache Kafka](https://img.shields.io/badge/Apache_Kafka-231F20?style=for-the-badge&logo=apachekafka&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?style=for-the-badge&logo=redis&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-2578B4?style=for-the-badge&logo=keycloak&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Kubernetes](https://img.shields.io/badge/Kubernetes-326CE5?style=for-the-badge&logo=kubernetes&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)

Event-Libris is a library API built with Spring Boot microservices and CQRS/Event
Sourcing. It manages books and employees, uses an Axon Saga to coordinate
borrowing and returns, and provides an in-app inbox and opt-in email
notifications. Keycloak handles login and roles, and Kafka carries borrowing
events to the email worker.

## System diagram

```mermaid
flowchart TD
    Keycloak["Keycloak"] -->|Issues JWT| Client["API client"]
    Client -->|Bearer token| Gateway["API Gateway"]
    Gateway -.->|Service discovery| Eureka["Eureka"]
    Gateway -->|Rate limits| Redis[(Redis)]

    Gateway --> Book["Book service"]
    Gateway --> Employee["Employee service"]
    Gateway --> Borrowing["Borrowing service"]
    Gateway --> Profile["User Profile service"]

    Book <--> Axon["Axon Server"]
    Employee <--> Axon
    Borrowing <--> Axon
    Book --> ReadModels[("Separate H2 read models")]
    Employee --> ReadModels
    Borrowing -->|Includes inbox| ReadModels

    Borrowing -->|Approval and return events| Kafka["Apache Kafka"]
    Kafka --> Worker["Email worker"]
    Worker -->|Find opted-in recipient| Profile
    Profile -->|Profiles and consent| Postgres[(PostgreSQL)]
    Worker -->|Record delivery outcomes| Postgres
    Worker -->|SMTP| Mail["Mailpit locally or SMTP relay"]
```

## Project structure

```text
Event-Libris/
├── api-gateway/          API routing, JWT authorization, Redis rate limiting
├── discoveryserver/      Eureka service registry
├── bookservice/          Book commands, events, and read model
├── employeeservice/      Employee commands, events, and read model
├── borrowingservice/     Borrow and return Sagas, inbox, Kafka publisher
├── userservice/          PostgreSQL-backed user profiles and email consent
├── notificationworker/   Kafka consumer, email templates, and delivery tracking
├── commonservice/        Shared Axon messages and API error handling
├── keycloak/             Realm import and user-profile configuration
├── docker/               Service image build files and Compose environment template
├── k8s/                  Local Kubernetes manifests and image import script
├── docs/                 Development guide and implementation plan
├── kustomization.yaml    Kubernetes deployment entry point
├── docker-compose.yml    Local Docker Compose stack
└── Run-Event-Libris.cmd  Windows launcher
```

## Quick start

Start Docker Desktop with Linux containers. From PowerShell in the repository root, run:

```powershell
.\Run-Event-Libris.cmd
```

The launcher creates `.env` with local credentials on first run, starts the
Compose stack with the email profile, and waits for the services to be ready.

| What | Where |
| --- | --- |
| API Gateway | [localhost:8080](http://localhost:8080) |
| Swagger UI | [localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| Keycloak | [localhost:8081](http://localhost:8081) |
| Mailpit | [localhost:8025](http://localhost:8025) |

To try the APIs, create an application user in Keycloak and authorize Swagger UI
with its access token. If Swagger UI is unavailable, set `API_DOCS_ENABLED=true`
in `.env` and rerun the launcher. [Create accounts and test the APIs](docs/local-development.md#run-locally-with-docker-compose)

```powershell
.\Run-Event-Libris.cmd status
.\Run-Event-Libris.cmd stop
```

## Further reading

- [Manual Compose setup and service ports](docs/local-development.md#run-locally-with-docker-compose)
- [Deploy locally on Kubernetes with k3d](docs/local-development.md#run-locally-on-kubernetes)
- [API routes and request examples](docs/local-development.md#api-overview)
- [Build and test all modules](docs/local-development.md#build-and-tests)
- [Development guide](docs/local-development.md)
- [Implementation plan and verification history](docs/implementation-plan.md)
