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
# Generate a signing key and paste it into JWT_SECRET (must be 32+ characters)
openssl rand -base64 48

docker compose up --build
```

`docker compose` aborts with a readable message if `JWT_SECRET`, `ADMIN_USER`, `ADMIN_PASSWORD`,
`GESTOR_USER`, `GESTOR_PASSWORD` or `POSTGRES_PASSWORD` are missing. No credential has a
fallback value anywhere in the code.

> Upgrading from a pre-security build? The `projects.owner_id` column is `NOT NULL`, which
> Hibernate cannot add to a table that already holds rows. Run `docker compose down -v` first.

## Security

| Concern | Decision |
|---------|----------|
| Authentication | Stateless JWT (HS256), issued by `POST /api/v1/auth/login` |
| Authorization | Three access levels per project, resolved in one place (`ProjectAccessPolicy`) |
| Unreachable project | Answers **404, not 403**, so a GESTOR cannot enumerate other people's projects |
| Reachable but not permitted | Answers **403** with a specific message: once the project is legitimately visible there is nothing left to hide |
| Passwords | BCrypt only. No DTO ever exposes the hash |
| Bootstrap accounts | Created on first start from environment variables, never hard-coded |
| Role changes | Authorities are reloaded from the database on every request, so they apply immediately |
| Traceability | `audit_logs` records logins and every create, update and delete |

### Project access levels

| | `ADMINISTRATOR` | `OWNER` | `COLLABORATOR` |
|---|---|---|---|
| Granted by | `ADMIN` role | owning the project | holding ≥ 1 assigned activity in it |
| Sees the project header | yes | yes | yes, read-only |
| Sees activities | all | all | only the ones assigned to them |
| Consolidated indicators cover | all activities | all activities | only their own activities |
| Rename / delete the project | yes | yes | no (403) |
| Edit an activity | any | any | only their own (403 otherwise) |
| Create an activity | yes | yes | yes — defaults to being assigned to them |
| Delete an activity | yes | yes | no (403) |

Reassigning an activity is allowed at every level. A collaborator handing over their last
activity in a project loses access to it on the next request; that is the intended effect.

The API reports the level in `accessLevel` and pre-computes `canManageProject`, so the UI hides
the buttons instead of restating the rule. Hiding a button is not a security boundary: every
rule above is enforced server-side and covered by `CollaboratorAccessIntegrationTest`.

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

## Demo data

`DemoDataInitializer` seeds 5 projects and 10 activities owned by the ADMIN account on first
start, so the dashboard is populated right after `docker compose up`. It is skipped when the
database already holds projects, so restarting against an existing volume changes nothing.

It replaced the earlier `data.sql`: the `owner_id` foreign key requires the users to exist
first, and Spring's SQL initialisation runs before any `ApplicationRunner`, so that ordering
could not be expressed in plain SQL.

The dataset deliberately covers every visual state: over/under budget, ahead/behind schedule,
exact parity, a project with no activities, and the two undefined-division cases (progress with
zero cost, cost with zero progress).

Set `SQL_INIT_MODE=never` to start with an empty database.

## Frontend routes

| Route | View | Access |
|-------|------|--------|
| `/login` | Centred login form | Public |
| `/dashboard` | Portfolio summary and projects needing attention | Any session |
| `/projects` | Project table with consolidated CPI and SPI tags | Any session, filtered by role |
| `/projects/:projectId` | Activity management, per-activity indicators and the PV/EV/AC chart | Any session, owner or ADMIN |
| `/admin/management` | Every project plus user creation and role assignment | `ADMIN` |
| `/admin/logs` | Audit trail | `ADMIN` |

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
