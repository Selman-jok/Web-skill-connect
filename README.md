# Skill Connect

Skill Connect is a RESTful and SOAP Web Service-based marketplace platform built with **Java 21**, **Spring Boot 3.4**, **PostgreSQL 16 (Docker)**, and an interactive web client. It connects customers with verified local skilled professionals across 21 trade categories.

## Features

- **RESTful Web Services (`/api/v1/*`)**: Registration, BCrypt-12 authentication with 64-hex Bearer tokens, worker directory & Haversine nearby search, service booking lifecycle (`pending` -> `accepted` -> `in_progress` -> `completed` -> `confirmed` / `cancelled` / `rejected`), reviews, ETB payment records, request messaging, portfolio uploads, worker verification workflow, role dashboards, and admin account governance.
- **SOAP Web Services (`/ws`)**: Contract-first XML Web Service with XSD schema (`src/main/resources/xsd/skillconnect.xsd`) and WSDL 1.1 published at [`/ws/skillconnect.wsdl`](http://localhost:8080/ws/skillconnect.wsdl), supporting `GetCategoriesRequest`, `SearchWorkersRequest`, `GetWorkerDetailsRequest`, `GetBookingStatusRequest`, `CreateBookingRequest`, and `GetPlatformStatsRequest`.
- **OpenAPI / Swagger Documentation**: Interactive API docs at [`/swagger-ui.html`](http://localhost:8080/swagger-ui.html) and `/v3/api-docs`.
- **Web Client & Built-in API Tester**:
  - Public Landing, Worker Directory, Geospatial Nearby Search, Worker Profile
  - Login (with development demo account quick-fill), Registration, Forgot/Reset Password
  - Customer, Worker, and Admin Workspaces (dashboards, 6-month charts, requests, favorites, portfolio, verification, messaging, profile, service location)
  - Bilingual English & Amharic UI (`Noto Sans Ethiopic`) and Light/Dark themes
  - Built-in **REST & SOAP API Testing Interface** at [`/api-tester`](http://localhost:8080/api-tester)
- **PostgreSQL Docker & Flyway Migrations**: 16 normalized relational tables (`V1__baseline.sql`, `V2__worker_service_location.sql`) and automated demo seeding (`21` verified trade professionals, `12` customers, `156+` bookings).

## Quick Start (Docker Compose)

```powershell
docker compose up -d --build --wait
```

Or run PostgreSQL in Docker and Spring Boot locally:

```powershell
docker compose up -d postgres --wait
gradle bootRun
```

## Development Demo Accounts

When `SKILLCONNECT_ENABLE_DEMO_LOGIN=true` (default for local dev), the login page offers quick-fill buttons with password `SkillConnectDemo2026!`:

| Role | Email |
|---|---|
| Customer | `demo-customer@example.test` |
| Approved Worker | `demo-worker@example.test` |
| Pending Worker | `demo-pending-worker@example.test` |
| Administrator | `demo-admin@example.test` |

## Documentation (`doc/`)

All formal project documentation aligned with `WEB Service PROJECT PROPOSAL FORMAT.pdf` is generated in both Word (`.docx`) and PDF (`.pdf`) formats inside [`doc/`](doc/):

- `01_Skill_Connect_Project_Proposal.docx` / `.pdf`
- `02_Functional_and_NonFunctional_Requirements.docx` / `.pdf`
- `03_System_Design_and_Database_Specification.docx` / `.pdf`
- `04_REST_and_SOAP_API_Specification.docx` / `.pdf`
- `05_Testing_and_Deployment_Guide.docx` / `.pdf`
- `diagrams/` — High-resolution System Architecture, Use Case, Sequence, Class, and ERD PNG diagrams.
