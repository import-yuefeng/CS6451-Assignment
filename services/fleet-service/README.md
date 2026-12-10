# Fleet service (port 8084)

The staff board, taken out of the monolith's fleet package. Staff use it to see the cars at a branch, add a car, and mark one available, under maintenance, or retired. Owner: Thomas.

| Endpoint | Who | Does |
|---|---|---|
| `GET /api/staff/fleet?location=FRA` | Staff | Cars at one branch |
| `POST /api/staff/fleet` | Staff | Add a car |
| `GET /api/staff/fleet/{unit}` | Staff | One car |
| `PATCH /api/staff/fleet/{unit}/status` | Staff | Available, maintenance, or retired |
| `GET /api/vin/{vin}` | Staff | Suggest a class and a year |

The gateway passes `X-User-Id` and `X-Role`. No headers means 401. A customer is 403.

A stored car is `available`, `maintenance`, or `retired`. Reserved and on rent are refused, because those come from a booking. This service writes the shared `vehicles` table and does not read `bookings`. A car going under maintenance needs a note on the request. That note is not a column, so it is not kept.

This folder has no Maven wrapper. From here:

```
cp ../../backend/.env .
../../backend/mvnw spring-boot:run
```

From the repo root:

```
./backend/mvnw -f services/fleet-service/pom.xml spring-boot:run
```

Tests, from the repo root:

```
./backend/mvnw -B -f services/fleet-service/pom.xml test
```
