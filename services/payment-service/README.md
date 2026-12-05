# Payment service (port 8082)

Cut from the monolith's `payment` package. Owner: Jagruti.

| Endpoint | Called by | Does |
|---|---|---|
| `POST /api/payments/{ref}/hold` | Booking, on reserve | €300 hold through the card gateway (Adapter) |
| `POST /api/payments/{ref}/release` | Booking, on cancel | Gives the hold back |
| `POST /api/payments/{ref}/settle` with `{"charge": 50.51}` | Booking, on close | Charges extras, then releases the hold |
| `GET /api/payments/{ref}` | Staff, debugging | Every hold, charge and release |

Every card operation passes through the interceptors (audit log, €5,000 charge limit). A declined card is
409 `payment_declined`; a blocked charge is 409 `payment_blocked`.

What changed from the monolith: `PaymentController` is new (in the monolith, `BookingService` called
`PaymentService` directly). Owns the `payments` table.

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` · Tests: `./mvnw test`
