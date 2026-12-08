# Booking service (port 8085)

Cut from the monolith's `booking` package (with `state/` and `charges/`). Owner: Snehal.

| Endpoint | Who | Does |
|---|---|---|
| `POST /api/bookings` | Customer | Reserve: eligibility, price check, free car, €300 hold |
| `GET /api/bookings/{ref}` · `PATCH` · `POST .../cancel` | Customer (own bookings only) | My booking, change, cancel |
| `GET /api/staff/bookings?location=FRA` · `GET /api/staff/bookings/{ref}` | Staff | Bookings board and one booking |
| `POST /api/staff/bookings/{ref}/checkout` · `/inspection` · `/close` | Staff | Hand over, price the return, close and charge |

What changed from the monolith: `BookingService` calls the other services over REST instead of Java calls
(`CustomerClient`, `PricingClient`, `PaymentClient`, set up in `RemoteConfig`). Each call passes on the gateway's
`X-User-Id` / `X-Role` headers, and an error from the other service (e.g. 409 `payment_declined`) is passed on as is.

| Monolith (Java call) | Now (REST) |
|---|---|
| `CustomerRepository.findById`, `CustomerService.checkEligibility` | Customer: `GET /api/customers/{id}`, `POST /api/eligibility` |
| `PricingService.simulate`, `PricingService.findQuote` | Pricing: `POST /api/quotes`, `GET /api/quotes/{id}` (**Pricing still has to add this one**) |
| `CatalogRepository.findLocation`, vehicle classes | Pricing: `GET /api/locations`, `GET /api/availability` |
| `PaymentService.hold` / `release` / `settle` | Payment: `POST /api/payments/{ref}/hold` · `/release` · `/settle` |

Owns the `bookings` and `booking_addons` tables. Still reads `users` (customer name) and `vehicles` (free cars) in
`D1BookingAdapter`: not split yet (Mazlami et al. leave the database split open as a limitation).

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` (with Customer, Pricing and Payment running) · Tests: `./mvnw test`
