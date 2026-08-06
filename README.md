# EVM Tracker

Fullstack application for calculating Earned Value Management (EVM) indicators.

## Structure

```
evm-tracker/
├── Dockerfile              # Multi-stage build: Angular -> Spring Boot -> JRE runtime
├── docker-compose.yml      # app-service (8080) + postgres-db (5432)
├── .dockerignore
├── .env.example
├── evm-tracker-api/        # Spring Boot 3.x backend
└── evm-tracker-ui/         # Angular 17 + PrimeNG frontend
```

## Stack

| Layer    | Technology                                                          |
|----------|---------------------------------------------------------------------|
| Backend  | Java 21, Spring Boot 3.3, Spring Web, Data JPA, Lombok, springdoc    |
| Frontend | Angular 17 (standalone components), PrimeNG 17, PrimeFlex            |
| Database | PostgreSQL 16                                                        |
| Runtime  | Single container (Angular assets served from Spring Boot `/static`)  |

## Run

```bash
cp .env.example .env
docker compose up --build
```

| Endpoint     | URL                                  |
|--------------|--------------------------------------|
| Application  | http://localhost:8080                |
| Swagger UI   | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs    |
| Health       | http://localhost:8080/actuator/health |

## Local development

Backend (requires a running PostgreSQL on 5432):

```bash
cd evm-tracker-api
mvn spring-boot:run
```

Frontend (proxies `/api` to `localhost:8080`):

```bash
cd evm-tracker-ui
npm install
npm start
```

## Frontend routes

| Route | View |
|-------|------|
| `/projects` | Project table with consolidated CPI and SPI tags |
| `/projects/:projectId` | Activity management, per-activity indicators and the PV/EV/AC chart |

## Frontend package layout

```
src/app
├── core/         # HTTP services and the error interceptor
│   ├── interceptors/  http-error.interceptor.ts
│   └── services/      project.service.ts · activity.service.ts
├── shared/       # Cross-cutting models and components
│   ├── models/        project · activity · evm-metrics · api-error
│   └── components/    evm-index-tag.component.ts
└── features/projects/
    ├── project-list/          # p-table of projects
    ├── project-detail/        # activities CRUD + consolidated indicators
    └── evm-comparison-chart/  # PV / EV / AC bar chart
```

## Conventions

- `PascalCase` for classes, interfaces, DTOs and entities; `camelCase` for variables, methods and properties.
- Business logic lives in `@Service` classes only. Controllers handle transport concerns.
- No magic numbers or strings — extract them into named constants or configuration.
- Comments explain *why*, never *what*. No commented-out code.

## Backend package layout

```
com.covalto.evmtracker
├── config       # Cross-cutting Spring configuration
├── controller   # REST endpoints (no business logic)
├── service      # Business logic, including EVM calculations
├── repository   # Spring Data JPA repositories
├── entity       # JPA entities
├── dto          # Request/response models
└── exception    # Custom exceptions and global handler
```
