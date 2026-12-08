# Fleet service (port 8084)

The staff board that is cut from the monolith's fleet package

| Endpoint | Who | Does |
|---|---|---|
| `GET /api/staff/fleet?location=FRA` | Staff | Cars at 1 branch |
| `POST /api/staff/fleet` | Staff | Add car |
| `GET /api/staff/fleet/{unit}` | Staff | One car |
| `PATCH /api/staff/fleet/{unit}/status` | Staff | Available, under maintenance or retired |
| `GET /api/vin/{vin}` | Staff | Suggest a class and year |

The gateway sends `X-User-Id` and `X-Role`. A customer is 403, and no headers is 401.

Stored status is available, under maintenance or retired. Reserved and on rent are refused, because they come from a booking. Owns the `vehicles` table in the shared D1 database, and it does not read `bookings`. The maintenance note is checked on the request. It's not a column on that table.

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` from `backend`'s wrapper if this folder has no wrapper: `./backend/mvnw -f services/fleet-service/pom.xml spring-boot:run`

Tests: `./backend/mvnw -B -f services/fleet-service/pom.xml test`
