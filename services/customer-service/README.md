# Customer service (port 8081)

Cut from the monolith's `customer` package. Owner: Jagruti.

- **Eligibility** (Chain of Responsibility: age, licence, history, payment card): `POST /api/eligibility`
- **Licence upload** (type and size checks): `POST /api/licenses`
- **Staff customer list** (search, paging) and **manager unblock**: `GET /api/staff/customers`, `POST /api/staff/customers/{id}/unblock`

What changed from the monolith:

- `auth/Auth` reads the caller from the gateway's `X-User-Id` / `X-Role` headers instead of the session.
- `catalog/CatalogDtos` keeps only `TripQuery` (the trip's shape); `pricing/LoyaltyTier` is a copied enum.
- Reads the `customers` table it owns, and `users` (shared reference data, for names).

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` · Tests: `./mvnw test`

```
curl -X POST localhost:8081/api/eligibility -H 'X-User-Id: c1' -H 'X-Role: customer' -H 'Content-Type: application/json' \
  -d '{"driver":{"firstName":"Jordan","lastName":"Reyes","dateOfBirth":"1991-04-12","phone":"+49 151","licenseNumber":"B072","licenseRegion":"Germany","licenseExpiry":"2030-01"},"trip":{"pickup":"FRA","dropoff":"FRA","from":"2026-12-20T10:00","to":"2026-12-24T10:00","driverAge":35}}'
```
