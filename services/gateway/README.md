# API gateway (port 8080)

The one address the frontend talks to (Vite proxies `/api` to 8080, as it did for the monolith). Owner: Tom.
Built from the monolith's `auth` package plus a small reverse proxy (`proxy/`), on plain Spring MVC.
Calls to the services use Java's own `java.net.http.HttpClient`.

**Signs users in.** `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/me`, `GET /api/staff/me` are answered
here. The session cookie (`roam_session`) stays at the gateway; it reads only the `users` table.
`GET /api/me` takes the profile from the customer service, `GET /api/staff/me` the branches from the pricing service.

**Routes** (`RouteTable`, longest prefix wins):

| Path | Service |
|---|---|
| `/api/bookings/**`, `/api/staff/bookings/**` | booking 8085 |
| `/api/quotes/**`, `/api/locations`, `/api/availability`, `/api/catalog`, `/api/staff/pricing/**` | pricing 8083 |
| `/api/eligibility`, `/api/licenses`, `/api/customers/**`, `/api/staff/customers/**` | customer 8081 |
| `/api/staff/fleet/**`, `/api/staff/vin/**` | fleet 8084 |
| `/api/payments/**`, anything else | 404: payment is only called by the booking service |

**Sets the headers.** For each forwarded request the gateway sets `X-User-Id` and `X-Role` from the session (none when
signed out). It copies only `Content-Type`, `Accept` and `Accept-Language` from the browser, so a browser cannot send
`X-Role: manager` itself. The body is passed on as raw bytes (JSON and the license upload alike), and the service's
status, body and content type come back unchanged. A service that does not answer gives 503 `service_unavailable`.

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` · Tests: `./mvnw test` (19 tests: routes, proxy against
stand-in services (`testing/FakeService`, a tiny real HTTP server), sign-in, startup) · End to end: `bash services/smoke-gateway.sh` from the repository root.
