# parcella-api

Backend of **Parcella**, a delivery management platform. A customer requests a delivery between two points, picks a driver from a filtered and sorted list, pays through escrow, and the delivery is confirmed with pickup and delivery codes.

It is a **local-only practice build**: no live GPS tracking, no routing engine, no WebSockets, no Docker, no hosting. The goal is learning Spring Boot, PostGIS and clean layering hands-on.

The Vue frontend lives in a separate repository, `parcella-web`.

## Status

| Slice | Scope | State |
|---|---|---|
| 1 | Scaffold, PostGIS, env config, health check | Done |
| 2 | Auth (JWT) and users | Done |
| 3 | Driver setup (vehicles, license, availability), admin verification | Done |
| 4 | Pricing, quote, user lookup, driver discovery, delivery creation and reading | Done |
| 5 | Campay payment and reconciliation | Next |
| 6 | Delivery lifecycle (accept, reject, cancel, codes, history, expiry) | Planned |
| 7 | Escrow release, driver wallet, withdrawals | Planned |
| 8 | Reviews, disputes, trust score, email notifications | Planned |
| 9 | Optional: Redis caching, rate limiting, polish | Planned |

A delivery can currently be created and read. It cannot be paid yet: `paymentStatus` is `null` and `allowedActions` is empty until slices 5 and 6.

## Stack

- Java 21, Maven
- Spring Boot 4.1.x (Spring Framework 7, Jakarta EE 11)
- PostgreSQL + PostGIS, Hibernate Spatial, Flyway
- Spring Security with the OAuth2 resource server (JWT validation only; tokens are issued by this app)
- MapStruct for DTO mapping, Lombok, Jakarta Bean Validation
- Redis (installed, not used yet; slice 9)
- Campay mobile money (payments, from slice 5) and Gmail SMTP (email, from slice 8)

## Prerequisites

Everything runs natively. Docker is not used.

| Tool | Notes |
|---|---|
| JDK 21 | |
| Maven | |
| PostgreSQL with the PostGIS extension | The database user must be allowed to run `CREATE EXTENSION`. Record your versions here: `PostgreSQL [x]`, `PostGIS [x]` |
| Redis | Installed locally, not required until slice 9. Record the version here: `Redis [x]` |
| A phone with MTN MoMo or Orange Money | Only for manual payment tests from slice 5 (see "Payments" below) |

## Setup

1. **Create the databases**

   ```sql
   CREATE DATABASE parcella;
   CREATE DATABASE parcella_test;
   ```

   Flyway enables the PostGIS extension in the first migration. If it fails with a permission error, run `CREATE EXTENSION postgis;` in both databases as a superuser.

2. **Create your `.env`** from the template and fill in the values:

   ```
   cp .env.example .env
   ```

   `.env` is gitignored. `.env.example` is committed and contains placeholders only. Never put real secrets in `.env.example`.

3. **Run the app**

   ```
   mvn spring-boot:run
   ```

   Or run `ParcellaApplication` from your IDE with the same variables set in the run configuration.

4. **Check it is alive**

   ```
   curl http://localhost:8080/api/v1/health
   ```

   The response includes the application status and the PostGIS version.

If a required secret is missing (for example `DB_PASSWORD`), the app refuses to start. That is intentional: secrets have no default.

## Environment variables

Check `.env.example` for the exact current list.

| Variable | Required | Purpose |
|---|---|---|
| `DB_URL` | no (default `jdbc:postgresql://localhost:5432/parcella`) | JDBC URL |
| `DB_USERNAME` | no (default `postgres`) | |
| `DB_PASSWORD` | **yes** | |
| `JWT_SECRET` | **yes** | HS256 signing secret, at least 32 bytes |
| `UPLOAD_DIR` | yes | Local folder for uploaded license images and avatars |
| `FRONTEND_URL` | no | Allowed CORS origin |
| `REDIS_HOST`, `REDIS_PORT` | no | Redis (unused until slice 9) |
| `PARCELLA_PRICING_BASE_FEE` | no (500) | Base delivery fee, XAF |
| `PARCELLA_PRICING_RATE_PER_KM` | no (100) | Fee per kilometre, XAF |
| `PARCELLA_PRICING_SIZE_SMALL` / `_MEDIUM` / `_LARGE` | no (0 / 300 / 800) | Package size surcharge, XAF |

Coming with later slices: `CAMPAY_BASE_URL`, `CAMPAY_APP_TOKEN` (slice 5), commission, refund fee and minimum withdrawal settings (slices 6 and 7), `MAIL_USERNAME`, `MAIL_APP_PASSWORD` (slice 8).

**Dev pricing is tiny on purpose.** The Campay sandbox sends real mobile money prompts and only accepts small amounts, so in your local `.env` use something like:

```
PARCELLA_PRICING_BASE_FEE=2
PARCELLA_PRICING_RATE_PER_KM=1
PARCELLA_PRICING_SIZE_SMALL=0
PARCELLA_PRICING_SIZE_MEDIUM=1
PARCELLA_PRICING_SIZE_LARGE=2
```

The defaults in `application.yml` are real-world numbers. Pricing is validated at startup: a missing or negative value stops the app with a message naming the property.

## Authentication in one minute

- `POST /api/v1/auth/register` creates a **customer** or **driver**. Admins cannot self-register; a dev-profile seeder creates one.
- `POST /api/v1/auth/login` returns `{ accessToken, tokenType, expiresIn, user }`.
- Send `Authorization: Bearer <accessToken>` on everything except the public endpoints (register, login, health, avatar images).
- There are no refresh tokens: when the token expires, log in again.
- The token carries the role (`CUSTOMER`, `DRIVER`, `ADMIN`) as a claim. The API checks it with `@PreAuthorize`.

## API overview

All endpoints are under `/api/v1`. Full request and response shapes, error cases and examples are in **`docs/api/slice-N.md`**, one file per slice. The shared conventions are below.

| Area | Endpoints |
|---|---|
| Auth and profile | `POST /auth/register`, `POST /auth/login`, `GET /me`, `PATCH /me` |
| Driver setup | `PATCH /drivers/me/availability`, `POST /drivers/me/license`, vehicle endpoints under `/drivers/me/vehicles` |
| Admin | `GET /admin/drivers`, `GET /admin/drivers/{id}`, `POST /admin/drivers/{id}/verification`, `GET /admin/users` |
| Deliveries | `POST /deliveries/quote`, `GET /deliveries/driver-candidates`, `POST /deliveries`, `GET /deliveries`, `GET /deliveries/{id}` |
| Lookup | `GET /users/lookup?email=` or `?phone=` |

Payment, lifecycle, wallet, review and dispute endpoints arrive with slices 5 to 8.

### Conventions

- JSON, ids are **UUID strings**, timestamps are ISO-8601 UTC, enums are uppercase strings.
- **Money is a whole number of XAF** (`long`). No decimals anywhere.
- Locations are `{ lat, lng, address }`. In PostGIS the order is (longitude, latitude).
- Lists are paged with `?page=0&size=20` (size is clamped to 1..100) and return `{ items, page, size, totalItems, totalPages }`.
- Image URLs (avatars) are **relative to the API base URL**, which already contains `/api/v1`.
- Errors follow RFC 9457 `ProblemDetail`:
  - **422**: validation failure, with `errors` as `{ field: [messages] }`. Nested body fields use dotted paths (`pickup.lat`); query parameters use the parameter name.
  - **400**: a body that is not valid JSON.
  - **401**: missing or invalid token. **403**: not allowed for your role.
  - **404**: not found, or not visible to you (an unpaid delivery is private to its sender).
  - **409**: conflict or illegal state (for example the chosen driver is no longer eligible).

## Project structure

```
src/main/java/com/carmineabk/parcella/
├── config/            # security, pricing properties, upload settings, CORS
├── web/v1/
│   ├── controller/    # thin controllers
│   ├── dto/{request,response}/   # records
│   └── mapper/        # MapStruct mappers and small helpers (AvatarUrls, DeliveryCodes)
├── service/           # business rules, @Transactional
├── repository/        # Spring Data interfaces (native @Query for PostGIS)
├── security/policy/   # authorization policy beans (DeliveryPolicy)
├── domain/
│   ├── entity/        # JPA entities (User inheritance: SINGLE_TABLE)
│   └── enums/
├── exception/         # @RestControllerAdvice, ProblemDetail, custom exceptions
└── (payment/, scheduler/, mail/ ... arrive with later slices)

src/main/resources/
├── application.yml
└── db/migration/      # V1__ ... Vn__ Flyway migrations
docs/api/              # one contract file per slice
```

Layering: **controller -> service -> repository**. Controllers only bind, validate and call a service. Services hold the rules and return response DTOs. Repositories hold queries.

## Database

- Flyway versioned migrations are the **only** schema source. Hibernate runs with `ddl-auto=validate`.
- Constraints live in SQL (check constraints, unique and partial unique indexes), not only in Java.
- **Never edit a migration that has already run.** Flyway will report a checksum mismatch. In development, drop and recreate the `parcella` database and restart.
- Enums are stored as text (`EnumType.STRING`), never as ordinals.
- Spatial queries use PostGIS functions in native queries. Latitude and longitude are passed as plain numbers and the point is built in SQL, so no JTS objects are bound into queries.

## Testing

```
mvn clean verify                          # everything
mvn -Dtest=DeliveryReadFlowTest test      # one class
```

- Integration tests run against the local `parcella_test` database. Flyway cleans and migrates it before each test class (clean is enabled only in the test profile).
- Test classes live directly in `com.carmineabk.parcella`; helpers are in `support/` (`AuthTestHelper` for real tokens, `DriverFixtures` for approved drivers with vehicles).
- Tests that create many rows are `@Transactional`, so they roll back after each test. Use random values for anything unique (emails, plates).
- Tests that depend on prices pin them with `@TestPropertySource`, so your `.env` cannot change expected totals.
- Payment tests will mock Campay with `MockRestServiceServer`. Automated tests never call the real sandbox.

## Payments (from slice 5)

- Campay sandbox: `https://demo.campay.net/api`, header `Authorization: Token <token>` (not `Bearer`). Every Campay path ends with a trailing slash.
- The sandbox sends **real USSD prompts to real phones** and accepts only small amounts.
- No webhook: the API polls Campay for the status of a payment (`GET /transaction/{reference}/`). A scheduled sweeper re-checks stale pending payments.
- "Escrow" is a ledger concept: funds sit in the Campay balance until the delivery completes.
- Refunds are net of a configurable mobile money fee (default 5%).
- Reference notes: `campay-api-reference.md` (kept in the Project files).

## Common problems

| Symptom | Likely cause |
|---|---|
| App fails at startup naming a property | A required value is missing (`DB_PASSWORD`, `JWT_SECRET`, a pricing value). Check `.env`. |
| `permission denied to create extension "postgis"` | The database user is not a superuser. Create the extension once as a superuser. |
| Flyway checksum mismatch | A migration that already ran was edited. Recreate the dev database. |
| `function st_makepoint ... does not exist` in tests | `parcella_test` has no PostGIS. Make sure Flyway ran on it. |
| Compile errors about `Pageable` or `DataWebProperties` | The IDE auto-imported the wrong class. Use `org.springframework.data.domain.Pageable`. |
| `DeliveryMapperImpl` cannot be found | MapStruct generates it at compile time. Run `mvn clean compile`. If it is still missing, the annotation processor is not running (check the compiler plugin). |
| Everything returns 401 right after login | The token expired (no refresh tokens) or the `Token`/`Bearer` prefix is wrong. |

## Working agreements

- One branch per slice, merged when its tests pass.
- Contract first: at the start of each slice the contract is written down in `docs/api/slice-N.md`; the frontend builds against it and logs anything missing in its `CONTRACT_REQUESTS.md`.
- Each slice ends with a handoff note (what was built, contract changes, decisions, and the root cause of every bug found) and a commit message.
- Related repository: `parcella-web` (Vue 3, TypeScript, Vuetify 4).