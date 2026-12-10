# Pricing + catalog service (port 8083)

Cut from the monolith's `pricing` and `catalog` packages. Owner: Tom.
They stay together because four pricing rules (`BaseRateRule`, `OnewayRateRule`, `AddonRateRule`, `TaxRateRule`)
read the catalog (`CatalogRepository`): splitting them would turn every quote into extra network calls.

| Endpoint | Who | Does |
|---|---|---|
| `GET /api/locations` · `GET /api/catalog` · `GET /api/availability?...` | Anyone | Branches, protections/add-ons/policies, classes free for a trip (422 for a bad trip) |
| `POST /api/quotes` | Anyone (signed-in customers get their tier and age) | Run the pricing pipeline, hand out a quote |
| `GET /api/quotes/{id}` | Booking service | **New.** The quote handed out earlier, 404 when unknown |
| `GET /api/staff/pricing/plugins` · `.../season/bands` · `POST /api/staff/pricing/simulate` | Staff | Pipeline, season bands, price simulator |
| `PUT /api/staff/pricing/plugins` · `PUT .../season/bands` | Manager | Publish changes |

What changed from the monolith:

| Monolith | Now |
|---|---|
| `PricingService` read tier and date of birth from `AccountRepository` (`users` + `customers` tables) | `CustomerClient` asks the customer service, `GET /api/customers/{id}`, with the caller's X-User-Id / X-Role. Customer service down: Blue tier, age 30 (the signed-out price) |
| `BookingService` called `PricingService.findQuote` in Java | `GET /api/quotes/{id}` |
| `Auth` read the session | `Auth` reads X-User-Id / X-Role set by the gateway (same 401 / 403 rules) |
| Quotes kept in a map in memory | Same. A restart of the pricing service forgets them: booking then answers 409 `price_changed` with a fresh quote |

Tables: owns `pricing_rules`, `season_bands`, `branches`, `vehicle_classes`, `protections`, `addons`.
Still reads `vehicles` and `bookings` in `D1CatalogRepository.countAvailability` (free cars for a trip): not split yet,
the database split is left open (Mazlami et al. work on source code only).

Run: `cp ../../backend/.env . && ./mvnw spring-boot:run` (customer service on 8081 for tier/age) · Tests: `./mvnw test`
(22 tests: quote lookup, tier/age from the customer service, CustomerClient against a stand-in service, HTTP endpoints,
two pricing rules, startup).
