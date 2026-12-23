# Home Repair Service Hub

Spring Boot REST API implementing **Lab 02** (DTOs + JPA CRUD), **Lab 03** (Jakarta Bean Validation, DB pagination, custom exceptions, centralized `GlobalExceptionHandler`), and the **Final Project** workflow (JWT auth, RBAC/ownership, quotes, atomic bookings, job tracking, notifications, photo uploads, OpenAPI, Docker, and CI).

- **Base Package**: `edu.sst.homerepairservicehub`
- **Entry Point**: `edu.sst.homerepairservicehub.HomeRepairServiceHubApplication`
- **Spring Application Name**: `Home Repair Service Hub`

---

## Setup & Running Locally

### 1. Default Run (File-Backed H2 — Zero Setup, Survives Restarts)
```bash
./mvnw spring-boot:run
```
- API Base URL: `http://localhost:8080`
- Swagger UI (OpenAPI 3): `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console` (`jdbc:h2:file:./data/homerepairdb`, user `sa`, empty password)

### 2. PostgreSQL Profile
```bash
export DB_URL=jdbc:postgresql://localhost:5432/homerepairdb
export DB_USERNAME=homerepair_user
export DB_PASSWORD=your_password
export JWT_SECRET=replace_with_at_least_32_random_characters
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

### 3. Docker Compose
```bash
cp .env.example .env
docker compose up --build
```

### 4. Run Tests
```bash
./mvnw test
```

---

## Lab 03: Validation, Pagination & Global Error Handling

### Customer Profiles (`/api/profiles`) & Repair Requests (`/api/listings`)
| Method | Path | Method Name | Returns | Validation |
|--------|------|-------------|---------|------------|
| `POST` | `/api/profiles` | `create` | `201` `CustomerProfileResponse` | `@Valid` `CustomerProfileCreateRequest` |
| `GET` | `/api/profiles` | `findAll` | `200` `CustomerProfilePageResponse` | `page >= 0` (default `0`), `1 <= size <= 100` (default `10`) |
| `GET` | `/api/profiles/{id}` | `findById` | `200` `CustomerProfileResponse` | `id > 0` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200` `CustomerProfileResponse` | `id > 0` + `@Valid` `CustomerProfileReplaceRequest` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200` `CustomerProfileResponse` | `id > 0` + `@Valid` `CustomerProfilePatchRequest` |
| `GET` | `/api/profiles/search` | `searchByTag` | `200` `CustomerProfilePageResponse` | `tag` required (1–40 chars trimmed), `page`, `size` |
| `POST` | `/api/listings` | `create` | `201` `RepairRequestResponse` | `@Valid` `RepairRequestCreateRequest` |
| `GET` | `/api/listings` | `findAll` | `200` `RepairRequestPageResponse` | `page`, `size` |
| `GET` | `/api/listings/{id}` | `findById` | `200` `RepairRequestResponse` | `id > 0` |
| `PUT` | `/api/listings/{id}` | `replace` | `200` `RepairRequestResponse` | `id > 0` + `@Valid` `RepairRequestReplaceRequest` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200` `RepairRequestResponse` | `id > 0` + `@Valid` `RepairRequestPatchRequest` |
| `GET` | `/api/listings/search` | `searchByTag` | `200` `RepairRequestPageResponse` | `tag` required (1–40 chars trimmed), `page`, `size` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200` `RepairRequestPageResponse` | `ownerId > 0`, `page`, `size` (`404` if owner missing) |

### Validation Rules
- `name` / `title`: required, nonblank, **2–100 chars after trimming**.
- `email`: required, valid email format, max **254 chars**, unique (case-insensitive).
- `description`: required, nonblank, **5–1000 chars after trimming**.
- `tags`: required array on `POST`/`PUT`, **0–10 tags**, each nonblank and **1–40 chars after trimming** (deduplicated case-insensitively).
- `ownerId`: required positive integer on listing `POST`/`PUT`.
- **`PATCH` behavior**:
  - **Omitted fields** remain unchanged.
  - **Explicit `null`** for `name`, `email`, `description`, `tags`, `title`, or `ownerId` is rejected with **HTTP `400`** before mutating any data.
  - **`"tags": []`** clears existing tags.
  - **Empty `{}`** is a valid no-op returning `200 OK`.

### Pagination Response Shape (`CustomerProfilePageResponse` / `RepairRequestPageResponse`)
All 5 collection endpoints query the database with `Pageable` sorted by `id` ascending and return:
```json
{
  "content": [],
  "page": 0,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```
When `totalElements == 0`, `totalPages` is `0` and both `first` and `last` are `true`. Out-of-range pages return `200 OK` with empty `content` and accurate totals.

### Custom Exceptions & `GlobalExceptionHandler`
All errors return `edu.sst.homerepairservicehub.dto.ErrorResponse`:
```json
{
  "status": 400,
  "message": "Validation failed",
  "path": "/api/profiles",
  "errors": { "name": "name must be between 2 and 100 characters" }
}
```
- `CustomerProfileNotFoundException` -> `handleCustomerProfileNotFound` (`404`)
- `RepairRequestNotFoundException` -> `handleRepairRequestNotFound` (`404`)
- `DuplicateCustomerProfileEmailException` -> `handleDuplicateCustomerProfileEmail` (`409`)
- `InvalidRequestException` -> `handleInvalidRequest` (`400`)
- `MethodArgumentNotValidException` -> `handleBodyValidation` (`400`)
- `ConstraintViolationException` / `HandlerMethodValidationException` -> `handleParameterValidation` (`400`)
- Unreadable body / wrong type / missing parameter -> `handleMalformedRequest` (`400`)
- Framework HTTP errors (`405`, `415`, `404`) preserve their status codes.
- `Exception` -> `catchAll` (`500`, message `"Internal server error"`, `errors: {}`, cause logged server-side).

---

## Final Project Workflow API (JWT Protected)
All `/api/requests/**`, `/api/quotes/**`, `/api/bookings/**`, and `/api/notifications/**` routes require `Authorization: Bearer <token>`:
- `POST /api/auth/register`, `POST /api/auth/login` (`CUSTOMER` / `PROVIDER`)
- `POST /api/requests`, `GET /api/requests?category=&area=`, `GET /api/requests/mine`, `GET /api/requests/{id}`, `POST /api/requests/{id}/cancel`, `POST|GET /api/requests/{id}/photo`
- `POST|GET /api/requests/{requestId}/quotes`, `GET /api/quotes/mine`, `POST /api/quotes/{quoteId}/withdraw`, `POST /api/quotes/{quoteId}/accept` (atomic pessimistic-locked booking transaction + `UNIQUE(request_id)`)
- `GET /api/bookings`, `GET /api/bookings/{bookingId}`, `PATCH /api/bookings/{bookingId}/status` (`SCHEDULED` -> `IN_PROGRESS` -> `COMPLETED`)
- `GET /api/notifications`, `PATCH /api/notifications/{id}/read`

---

## Verification
Import [`Home_Repair_Service_Hub.postman_collection.json`](Home_Repair_Service_Hub.postman_collection.json) for interactive testing, or run `./mvnw test` to execute:
- `HomeRepairServiceHubApplicationTests` (all Lab 02 & Lab 03 rules, pagination, explicit-`null` `PATCH`, empty `{}` no-op, validation, `400`/`404`/`405`/`409`)
- `GlobalExceptionHandlerTest` (`catchAll` safe `500` response)
- `FinalProjectWorkflowTests` (end-to-end JWT workflow, address privacy, RBAC, notifications, photo upload, and 2-thread concurrent quote acceptance proof)
