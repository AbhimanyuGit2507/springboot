# Home Repair Service Hub

Spring Boot REST API implementing **both** the **Lab 02** foundation (`CustomerProfile` + `RepairRequest` DTO APIs) **and** the **Final Project** end-to-end marketplace workflow (JWT authentication, role/ownership enforcement, photo uploads, quotes, atomic bookings, job tracking, in-app notifications, OpenAPI, Docker, and CI).

- **Base Package**: `edu.sst.homerepairservicehub`
- **Entry Point**: `edu.sst.homerepairservicehub.HomeRepairServiceHubApplication`
- **Spring Application Name**: `Home Repair Service Hub`

---

## Setup & Running Locally

### 1. Default Run (File-Backed H2 — Zero Setup, Survives Restarts)
Data persists in `./data/homerepairdb.mv.db` across server restarts.

```bash
./mvnw spring-boot:run
```

- API Base URL: `http://localhost:8080`
- Swagger UI (OpenAPI 3): `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- H2 Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/homerepairdb`, user `sa`, empty password)

### 2. Run with PostgreSQL (`postgres` profile)
No credentials are committed. Set environment variables (see `.env.example`):

```bash
export DB_URL=jdbc:postgresql://localhost:5432/homerepairdb
export DB_USERNAME=homerepair_user
export DB_PASSWORD=your_password
export JWT_SECRET=replace_with_at_least_32_random_characters
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

*(If `JWT_SECRET` is left empty locally, an ephemeral 256-bit HS256 signing key is generated on startup and logged as a warning.)*

### 3. Run with Docker Compose
```bash
cp .env.example .env
docker compose up --build
```

### 4. Run Tests
```bash
./mvnw test
```
GitHub Actions CI (`.github/workflows/ci.yml`) runs `./mvnw test -B` on every push and pull request.

---

## Final Project Workflow API (JWT Protected)

All `/api/requests/**`, `/api/quotes/**`, `/api/bookings/**`, and `/api/notifications/**` endpoints require `Authorization: Bearer <token>`.

### Authentication (`/api/auth`)
| Method | Path | Access | Description |
|--------|------|--------|-------------|
| `POST` | `/api/auth/register` | Public | Register `CUSTOMER` or `PROVIDER` (`CUSTOMER` also links a `CustomerProfile`) |
| `POST` | `/api/auth/login` | Public | Authenticate and receive a JWT access token |

### Repair Requests & Discovery (`/api/requests`)
| Method | Path | Access | Description |
|--------|------|--------|-------------|
| `POST` | `/api/requests` | `CUSTOMER` | Post a job with `category`, `area`, `exactAddress`, `preferredDate`, and `tags` |
| `GET` | `/api/requests?category=&area=` | Authenticated | Browse `OPEN` requests (`exactAddress` hidden except to the owning customer) |
| `GET` | `/api/requests/mine` | `CUSTOMER` | List own posted requests (includes `exactAddress`) |
| `GET` | `/api/requests/{id}` | Authenticated | View request (`exactAddress` visible **only** to owner or booked provider) |
| `POST` | `/api/requests/{id}/cancel` | Owner `CUSTOMER` | Cancel an `OPEN` request and close any `PENDING` quotes |
| `POST` | `/api/requests/{id}/photo` | Owner `CUSTOMER` | Upload repair photo (`JPEG`/`PNG`/`WEBP`, max 5 MB) |
| `GET` | `/api/requests/{id}/photo` | Authenticated | Retrieve uploaded repair photo |

### Quotes & Atomic Booking (`/api/requests/{requestId}/quotes`, `/api/quotes`)
| Method | Path | Access | Description |
|--------|------|--------|-------------|
| `POST` | `/api/requests/{requestId}/quotes` | `PROVIDER` | Submit one active (`PENDING`) quote on an `OPEN` request (`409` on duplicate/closed) |
| `GET` | `/api/requests/{requestId}/quotes` | Owner / Quoting `PROVIDER` | Owner compares all quotes (sorted by price); provider sees only their own |
| `GET` | `/api/quotes/mine` | `PROVIDER` | List own submitted quotes |
| `POST` | `/api/quotes/{quoteId}/withdraw` | Quote `PROVIDER` | Withdraw a `PENDING` quote |
| `POST` | `/api/quotes/{quoteId}/accept` | Request `CUSTOMER` | Atomically accept quote, create `Booking` (`SCHEDULED`), close competing quotes (`REJECTED`), mark request `BOOKED`, notify winning provider |

### Bookings & Job Tracking (`/api/bookings`)
| Method | Path | Access | Description |
|--------|------|--------|-------------|
| `GET` | `/api/bookings` | Authenticated | List own bookings (customer or provider) |
| `GET` | `/api/bookings/{bookingId}` | Customer or booked `PROVIDER` | View booking with agreed price, agreed date, and `exactAddress` (`403` for others) |
| `PATCH` | `/api/bookings/{bookingId}/status` | Booked `PROVIDER` only | Transition `SCHEDULED` -> `IN_PROGRESS` -> `COMPLETED` and notify customer (`409` on invalid jump) |

### In-App Notifications (`/api/notifications`)
| Method | Path | Access | Description |
|--------|------|--------|-------------|
| `GET` | `/api/notifications` | Authenticated | List own notifications (newest first) |
| `PATCH` | `/api/notifications/{id}/read` | Recipient | Mark notification as read |

### Concurrency & Privacy Guarantees
- **One booking per request**: `QuoteBookingService.acceptQuote` runs in a single `@Transactional` boundary, locks the `RepairRequest` row with `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`findByIdForUpdate`), checks `status == OPEN`, closes all competing `PENDING` quotes as `REJECTED`, and saves the `Booking` backed by a DB `UNIQUE(request_id)` constraint.
- **No further quotes after closing**: `submitQuote` acquires the same row lock and rejects non-`OPEN` requests with `409 Conflict`.
- **Private address protection**: `exactAddress` is excluded (`@JsonInclude(NON_NULL)`) from browse/detail responses for everyone except the owning customer and the booked provider. Other providers receive `403 Forbidden` on `GET /api/bookings/{id}` and `PATCH /api/bookings/{id}/status`.

---

## Lab 02 Endpoints (`/api/profiles`, `/api/listings`)

Retained with exact package names, class names, method names, and DTO contracts from Lab 02 (kept accessible without JWT so Lab 02 checks work out of the box):

| Module | Base Path | Endpoints |
|--------|-----------|-----------|
| `CustomerProfileController` | `/api/profiles` | `POST /`, `GET /`, `GET /{id}`, `PUT /{id}`, `PATCH /{id}`, `GET /search?tag=` |
| `RepairRequestController` | `/api/listings` | `POST /`, `GET /`, `GET /{id}`, `PUT /{id}`, `PATCH /{id}`, `GET /search?tag=`, `GET /by-owner/{ownerId}` |

- **`PUT` (full replace)**: Replaces all editable fields while preserving `id` and `createdAt`; `null` or `[]` clears `tags`.
- **`PATCH` (partial update)**: **Omitted fields and explicit `null` values leave existing stored values unchanged.** Invalid non-null values return `400 Bad Request`.
- **Repositories**: `CustomerProfileRepository` (`findByEmailIgnoreCase`, JPQL `findDistinctByTag`) and `RepairRequestRepository` (JPQL `findDistinctByTag`, `findByOwner_Id`).

---

## Sample End-to-End Demo Flow
See [`Home_Repair_Service_Hub.postman_collection.json`](Home_Repair_Service_Hub.postman_collection.json) for a ready-to-import collection covering both Lab 02 and the Final Project flow:
1. Register `CUSTOMER` (Sam) and two `PROVIDER`s (Winner Plumbing, Other Plumbing).
2. Sam posts a plumbing job (`exactAddress: "42B Maple Street, Apt 301"`) and uploads a photo.
3. Both providers browse `GET /api/requests?category=Plumbing&area=North District` (neither sees `exactAddress`) and submit quotes.
4. Sam compares quotes and accepts one -> booking created (`SCHEDULED`), competing quote `REJECTED`, winning provider notified.
5. Competing provider gets `403` on the booking and still cannot see `exactAddress`.
6. Booked provider transitions `SCHEDULED` -> `IN_PROGRESS` -> `COMPLETED`; Sam receives in-app notifications.

---

## Verification Results
- `HomeRepairServiceHubApplicationTests` (Lab 02): empty lists (`200 []`), create (`201`), duplicate email (`409`), mixed-case complete-tag vs partial-tag search, `PUT`/`PATCH` explicit `null` preservation, ownership lookup/transfer, missing IDs (`404`), and invalid input (`400`).
- `FinalProjectWorkflowTests` (Final Project): full end-to-end flow with JWT auth, photo upload/download, private address masking, RBAC (`403`), notifications, quote withdrawal, request cancellation, and a multi-threaded **concurrent quote acceptance test** proving exactly one `201 Created`, one `409 Conflict`, one `Booking`, and one `REJECTED` competing quote.
- Restart persistence verified on the packaged JAR against the file-backed H2 database.
