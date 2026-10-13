# Roam backend (Spring Boot)

REST API for the Roam car rental frontend. The contract is [`../docs/openapi.yaml`](../docs/openapi.yaml), with real examples in [`../docs/API.md`](../docs/API.md).

**Status: a skeleton.** All 31 endpoints exist and answer with fixed sample data, and the frontend runs against it end to end (search → extras → driver check → reserve → booking page, and every staff page). Sign-in and the list filters work; nothing else has logic and nothing is saved, so every quote and booking is the same sample. Implementing the business rules is your job. A complete in-memory implementation of every rule is kept in [`../backend-reference`](../backend-reference) to compare against.

## Run it

Requirements: JDK 21 or newer. Maven isn't needed because `./mvnw` downloads it.

```bash
./mvnw spring-boot:run          # http://localhost:8080/api  (try /api/locations in a browser)
./mvnw test                     # smoke test: every endpoint answers
./mvnw package && java -jar target/rental-0.0.1-SNAPSHOT.jar
```

Frontend against this server:

```bash
cd ../frontend && VITE_USE_MOCKS=false npm run dev     # Vite proxies /api → localhost:8080
```

Sample accounts: `jordan@roam.test`, `priya@roam.test` (customers), `ana@roam.test` (staff), `lena@roam.test` (manager). The password for all of them is `roam-demo`.

## Layout (plain MVC)

```
org.roam.rental
  RentalApplication     main()
  auth/      login, logout, me            + Auth (login/role check), Role, SessionUser, Account
  catalog/   locations, availability, catalog
  pricing/   quotes, pricing plug-ins, season bands, simulator
  customer/  eligibility, license upload, staff customer list, unblock
  fleet/     staff fleet board, vehicle detail, status changes, VIN decode, add car
  booking/   customer bookings, staff board, checkout, inspection, close
  common/    ApiException + GlobalExceptionHandler (error JSON), Money, WebConfig
```

Every feature package has the same files:

| File | Role | Rule |
|---|---|---|
| `XxxController` | Controller | HTTP only: path, parameters, `@Valid`, the login check, then one service call. |
| `XxxService` | Business logic | A plain `@Service` class. Spring creates one shared instance (Singleton). Each method's Javadoc lists its business rules and 404/409/422 cases; the `// TODO` says what is faked today. |
| `XxxRepository` + `InMemoryXxxRepository` | Data access (interface + implementation) | The service only sees the interface. The in-memory class holds fixed sample data; a database version would be a second implementation. |
| `XxxDtos` | Model / JSON shapes | Nested Java records whose field names match openapi exactly. Enums serialize lowercase (`on_rent`). |

Request path: `Controller → Service → Repository`. Start reading at `catalog/CatalogController`.

Patterns in place: MVC, Singleton (Spring beans), Repository. The assignment asks for four design patterns; natural additions are Strategy for the pricing rules (already named in the requirements) and State for the booking lifecycle.

### Conventions

- **Errors:** throw `ApiException` from anywhere (`ApiException.invalid(msg, fields)`, `.conflict(...)`, `.notFound(...)`). The response is `{"error": {code, message, fields}}`. `@Valid` failures become 422 with `fields` keyed by the request field name. The UI shows these messages to customers.
- **Login:** cookie session (`roam_session`). First line of a controller method: `Auth.requireCustomer(request)`, `Auth.requireStaff(request)` or `Auth.requireManager(request)`; they return the `SessionUser` or throw 401/403. Use `Auth.currentUser(request)` on public endpoints (null when signed out).
- **Money:** `BigDecimal` in EUR with 2 decimals (`Money.eur(...)`).
- **Time:** `LocalDateTime` in JSON looks like `2026-10-16T10:00`.

## Implementing a feature

1. Pick a service and read the Javadoc on each method; that is the specification. `../docs/API.md` has example requests and responses.
2. Replace the fixed return value with real logic. Keep the method signatures so the controller doesn't change.
3. Add `save` methods to the repositories when something has to be stored. For a database, write a second implementation of each repository interface (`spring-boot-starter-data-jpa` with H2 is the usual next step).
4. Store password hashes, never plain text.
5. Add tests next to `SmokeTest`.

`../backend-reference` also contains `ContractReplayTest`, which replays every example in `../docs/api-examples.json` and checks status codes and field names. Copy it back once the rules are implemented.

## Implementation status

How much of the contract in [`../docs/API.md`](../docs/API.md) the skeleton does today (2026-10-13). Update this as rules are implemented.

All 31 endpoints exist with the documented methods, paths, roles and response fields, and the frontend runs against them end to end (`VITE_USE_MOCKS=false`). Replaying the 50 recorded examples in [`../docs/api-examples.json`](../docs/api-examples.json): 33 answer with the documented status and fields, 17 don't, all because a rule isn't implemented yet. No response has a wrong shape.

**Works**

- Sign-in, sign-out, the session cookie, and the role checks (401 signed out, 403 wrong role, manager-only endpoints).
- The error envelope from API.md section 3, and 422 for missing or malformed request fields.
- `GET /staff/fleet` filters (`status`, `classId`, `search`) and the `stage` filter of `GET /staff/bookings`.
- 404 for an unknown vehicle unit, booking ref or customer id.

**Fixed sample data, no rules yet**

| Area | Today | Missing (rules are in API.md section 5) |
|---|---|---|
| Availability | Always the same six classes and prices | Branch and age validation, free cars per class for the dates, per-trip prices |
| Quotes, simulator | Always the same quote (SUV, 4 days, GPS, €325.58) whatever is requested | The whole pricing pipeline; remembering quotes by `quoteId` |
| Pricing admin | `PUT` plug-ins and season bands return the current lists unchanged | Validation (422) and saving |
| Eligibility | Always eligible, four passing checks | The four checks; `heldUntil`, `headline`, `explanation`, `fixes` when not eligible |
| License upload | Always `verified`; the file is ignored | File checks (422), storing the file, updating the driver profile |
| Customer bookings | `POST /bookings` always returns the sample booking `RM-48213`; `GET`, `PATCH` and cancel only know that ref and change nothing | Terms check (422), `not_eligible` and `price_changed` (409), assigning a unit, saving, re-pricing on change, ownership check |
| Fleet | Six sample cars for every branch; status changes and new cars aren't saved | Branch access (403), per-branch cars, status rules (409, 422), repair tickets, VIN decoding, paging |
| Staff customers | Three sample customers; unblock returns the customer unchanged | Search, paging, note validation (422), lifting the block |
| Staff bookings | Four sample rows with fixed counts; checkout answers `on_road` without saving; inspection always prices nothing extra; close returns the sample booking | Branch access (403), real counts, stage changes (409), late / fuel / damage charges |

Nothing is persisted: every repository is an in-memory class with fixed data, and sessions are lost when the backend restarts.

## Deployment (demo)

https://car.tomzhu.org serves the frontend from the R4S. Its Caddy proxies `/api/*` to this app on the Mac (`192.168.178.155:8080`). The app listens on all interfaces (`server.address: 0.0.0.0`) for that reason. Frontend (in `frontend/`): `npm run deploy:live` (real backend) or `npm run deploy:demo` (MSW mocks, no backend needed).
