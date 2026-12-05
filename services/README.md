# Roam car rental as microservices (CS6451 Part 2)

The Part 1 monolith (`backend/`) split into one Spring Boot app per business area. The split comes from
Mazlami et al. (2017), see `migration/mazlami/`, checked against our domain.

| Service | Folder | Port | Owner | Main endpoints |
|---|---|---|---|---|
| Gateway | `gateway/` | 8080 | Tom | routes `/api/*` to the services below; signs users in |
| Customer | `customer-service/` | 8081 | Jagruti | `/api/eligibility`, `/api/licenses`, `/api/staff/customers`, `/api/customers/{id}` (for Booking) |
| Payment | `payment-service/` | 8082 | Jagruti | `/api/payments/{ref}/hold` · `/release` · `/settle` |
| Pricing + Catalog | `pricing-service/` | 8083 | Tom | `/api/quotes`, `/api/catalog`, `/api/availability`, `/api/staff/pricing/**` |
| Fleet | `fleet-service/` | 8084 | Thomas | `/api/staff/fleet/**`, `/api/vin/{vin}` |
| Booking | `booking-service/` | 8085 | Snehal | `/api/bookings/**`, `/api/staff/bookings/**` |

## Rules every service follows

1. **Own app, own port.** Copy your package from `backend/` plus `common/`; start with `./mvnw spring-boot:run`.
2. **REST between services, never Java calls.** Booking calls Customer (`POST /api/eligibility`), Pricing (`POST /api/quotes`)
   and Payment (`/api/payments/{ref}/...`).
3. **Who is calling** comes from the gateway in headers: `X-User-Id` and `X-Role` (`customer`, `staff`, `manager`).
   When one service calls another, it forwards the same two headers.
4. **Own tables only.** Same D1 database (`.env` with `DB_URL`, `DB_SECRET` in each service folder), but a service only
   reads and writes its own tables (shared reference data such as `users` is noted in the report).
5. **At least 2 tests per service:** `./mvnw test`.

## Try a service on its own (no gateway needed)

```
cd services/payment-service && cp ../../backend/.env . && ./mvnw spring-boot:run
curl -X POST localhost:8082/api/payments/RM-TEST/hold -i
```

## End-to-end check (customer + payment)

Start both services (one terminal each), then run the smoke script from the repository root:

```
cd services/customer-service && ./mvnw spring-boot:run
cd services/payment-service && ./mvnw spring-boot:run
bash services/smoke-customer-payment.sh
```

