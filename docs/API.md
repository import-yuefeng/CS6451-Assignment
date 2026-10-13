# Roam REST API

The contract between the Roam web frontend and the backend. The backend owns every business rule: availability, pricing, driver eligibility, fleet status and the booking lifecycle. The frontend only renders what these endpoints return and shows validation messages next to the fields they name.

- **Machine-readable spec:** [`openapi.yaml`](./openapi.yaml). Import it into Postman, Insomnia or a code generator.
- **Reference implementation:** [`src/mocks/handlers.ts`](../src/mocks/handlers.ts) and [`src/mocks/pricing.ts`](../src/mocks/pricing.ts). Every example below is the real output of these mocks.
- **TypeScript types:** [`src/api/types.ts`](../src/api/types.ts). Keep these, `openapi.yaml` and this file in sync.

> Examples are generated with `npm run docs:examples`, which calls each mock endpoint and rewrites the blocks between `<!-- ex:… -->` markers. Don't edit those blocks by hand.

## Contents

1. [Conventions](#1-conventions)
2. [Errors](#2-errors)
3. [Domain rules](#3-domain-rules)
4. [Customer endpoints](#4-customer-endpoints)
5. [Staff · fleet](#5-staff--fleet)
6. [Staff · customers](#6-staff--customers)
7. [Staff · pricing](#7-staff--pricing)
8. [Staff · bookings](#8-staff--bookings)
9. [Not built yet: what the backend still needs](#9-not-built-yet-what-the-backend-still-needs)
10. [Endpoint index](#10-endpoint-index)

---

## 1. Conventions

| Topic | Rule |
|---|---|
| Base URL | `/api`. In development the Vite server proxies `/api` to `http://localhost:8080`. In production, set `VITE_API_BASE_URL` if the API is on another origin. |
| Format | JSON in and out, `Content-Type: application/json`, UTF-8. |
| Money | **EUR**, a JSON number with 2 decimals (`539.4` means €539.40). Never strings, never cents. Every price-bearing response includes `"currency": "EUR"`. |
| Rounding | Round half up to 2 decimals **after every pricing step**, then add. `runningTotal` on each quote line is the rounded total so far. |
| Date-times | Local time at the pick-up branch, ISO 8601 without a zone: `2026-10-16T10:00`. Branches are in `Europe/Berlin` / `Europe/Amsterdam`; store UTC internally if you like, but send and accept local. |
| Dates / months | `YYYY-MM-DD` (date of birth), `YYYY-MM` (license expiry), `MM-DD` (season bands). |
| IDs | Location `code` (`FRA`), class `id` (`suv`), vehicle `unit` (`FRA-0142`), booking `ref` (`RM-48213`), customer `id`. All are strings. |
| Distances | Kilometres. Odometer values are integers in km. |
| Customer-facing text | Strings such as quote `label`, check `detail`, error `message` and `fields` are **shown verbatim**. Write them for customers: plain language, no codes. |
| Credentials | The client sends `credentials: 'include'`, so cookie sessions work. If the API is cross-origin, enable CORS with credentials. See [§9](#9-not-built-yet-what-the-backend-still-needs) for auth. |
| Latency | `POST /quotes` is called on every change on the Extras page. Keep it under 200 ms. |

## 2. Errors

Every non-2xx response has this body:

```json
{ "error": { "code": "validation_failed", "message": "Some trip details need a look.", "fields": { "to": "Return has to be after pick-up." } } }
```

| Status | `code` | When | What the UI does |
|---|---|---|---|
| 400 | `bad_request` | Body isn't valid JSON or misses required keys | Shows `message` in a toast |
| 401 | `unauthenticated` | Not signed in *(not built yet)* | Should redirect to sign-in |
| 403 | `forbidden` | Signed in, wrong role *(not built yet)* | Shows `message` |
| 404 | `not_found` | Unknown `ref`, `unit` or `id` | Shows a not-found notice |
| 409 | `conflict`, `not_eligible` | A business rule blocks the action (car still on rent, wrong booking stage, driver not eligible) | Shows `message`, and rolls back optimistic UI |
| 422 | `validation_failed` | One or more fields are invalid | Puts each `fields[key]` message under the matching input |
| 5xx | any | Server fault | Generic toast; the request can be retried |

**The keys in `fields` must match request field names** (`pickup`, `to`, `dateOfBirth`, `licenseExpiry`, `plate`, `reason`, `note`, `acceptedTerms`…). For season bands they're band ids, and for pipeline order the key is `order`.

<!-- ex:availability_422 -->
```http
GET /api/availability?pickup=FRA&dropoff=XXX&from=2026-10-20T10:00&to=2026-10-16T10:00&driverAge=19
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "Some trip details need a look.",
    "fields": {
      "dropoff": "Choose a return location from the list.",
      "to": "Return has to be after pick-up.",
      "driverAge": "Drivers must be 21 or older."
    }
  }
}
```
<!-- /ex -->

## 3. Domain rules

These rules live in the backend. The mocks implement them so the UI can be built; treat the numbers as defaults that staff can change.

### 3.1 Rental length

`days = ceil((to − from) / 24 h)`, minimum 1. Oct 16 10:00 → Oct 20 10:00 is 4 days; returning at 10:01 would make it 5 days, but the late-return policy (§3.6) applies first at check-in.

### 3.2 Pricing pipeline

A quote is produced by running the **enabled plug-ins in their configured order** (staff can reorder and toggle them, see §7). Each plug-in appends one or more `QuoteLine`s:

| Order | Plug-in `id` | Kind | Effect | Default values |
|---|---|---|---|---|
| 1 | `base` | base | `class base rate × days` | Compact 42, Midsize 58, SUV 64, Premium 96, Minivan 78, Convertible 88 €/day |
| 2 | `season` | multiplier | × multiplier of the band containing the pick-up date | Winter 0.90 (Jan 6–Mar 14), Spring break 1.15 (Mar 15–Apr 12), Summer 1.25 (Jun 1–Aug 31), Autumn shoulder 1.10 (Sep 1–Nov 20), Holidays 1.30 (Nov 21–Jan 5), otherwise 1.00 |
| 3 | `length` | multiplier | Discount by rental length | 3–6 days × 0.95, 7+ days × 0.85 |
| 4 | `loyalty` | multiplier | Loyalty tier discount | Blue 1.00, Silver 0.95, Gold 0.90 |
| 5 | `young` | per day | Surcharge for drivers aged 21–24 | +€25/day; otherwise a `skipped` line |
| 6 | `oneway` | fee | One-way drop-off fee from a route table | FRA↔MUC 95, FRA↔BER 120, FRA↔AMS 45, MUC↔BER 140, other routes 150 |
| 7 | `addons` | per day | Each add-on and the protection tier × days | GPS 9, child seat 12, extra driver 15; protection Basic 0, Standard 16, Full 28 €/day |
| 8 | `tax` | tax | × rate of the **pick-up** branch on the total so far | FRA 11.5 %, MUC 12.25 %, BER 10 %, AMS 10.5 % |
| – | `flash` | multiplier | Draft promo, disabled | Fri–Sun × 0.85 |

Rules that must hold:

- A multiplier applies to the **running total** at its position. Its line `amount` is `round(total × m) − total`, a signed delta.
- `base` must be first and `tax` must be last among enabled plug-ins. `PUT /staff/pricing/plugins` rejects anything else with 422.
- `skipped` lines (amount 0) are returned so staff can see why a plug-in did nothing. The customer UI hides them.
- **Worked example** (SUV, FRA→MUC, Oct 16–20, Gold, GPS + Full cover): 256.00 → +25.60 → −14.08 → −26.75 = **240.77** rental, +95 one-way, +36 GPS, +112 Full cover = 483.77, +55.63 tax = **€539.40**.
- `perDay` on availability = (base + multipliers) / days, before fees, add-ons and tax: SUV 240.77 / 4 = **60.19**.

### 3.3 Driver eligibility

`POST /eligibility` runs four checks. Each returns `pass`, `warn` or `fail`. The driver is eligible when **no check fails**; warnings are allowed.

| Check `id` | pass | warn | fail |
|---|---|---|---|
| `age` | 25 or older at pick-up | 21–24 (young-driver fee applies) | under 21 |
| `license` | Expiry month after the return month | Expires during the trip | Expiry month before the pick-up month |
| `history` | No blacklist entry | – | On the blacklist (unpaid damage, fraud…) |
| `payment` | Card on file can take the €300 hold | – | Hold declined |

When `eligible` is `false`, also return `heldUntil` (the car is kept until then), a customer-facing `headline` and `explanation`, and `fixes`: the options the UI turns into buttons (`upload_license`, `change_driver`, `call`).

> ⚠️ `trip.driverAge` (chosen on the search page, used for pricing) and the age computed from `driver.dateOfBirth` can differ. At `POST /bookings`, recompute from the date of birth and re-price if the age band changed.

### 3.4 Booking lifecycle (customer view)

```
reserved ──checkout──▶ picked_up ──(on the road)──▶ returned ──close──▶ closed
    │
    └──cancel──▶ cancelled        (free until 24 h before pick-up)
```

`Booking.timeline` is the server's rendering of this for the customer: 5 steps (`reserved`, `picked_up`, `on_road`, `returned`, `closed`), each `done` / `current` / `todo`.

### 3.5 Vehicle status (fleet board)

`available`, `reserved`, `on_rent`, `maintenance`, `retired`. Staff move cars by dragging between columns, which calls `PATCH /staff/fleet/{unit}/status`. Rules:

- `on_rent → available` is **409**: a car comes back through the booking check-in, not the board.
- `→ maintenance` requires a `reason` (422 without it) and opens a repair ticket. Open bookings for that car should be moved to another unit.
- `retired` is terminal.

### 3.6 Return charges

At return inspection (`POST /staff/bookings/{ref}/inspection`):

| Charge | Rule |
|---|---|
| Late return | 29 minutes of grace after the booked return time, then €16 per started hour |
| Refuel | Missing eighths × 7 L × €1.90 (a 56 L tank) |
| Damage | Listed per zone; the amount depends on the protection tier (€0 under Full cover) |
| Tax | Pick-up branch rate on the new charges |

The card hold (€300) is released when the booking is closed.

---

## 4. Customer endpoints

### `GET /locations`

The branches available for pick-up and return.

<!-- ex:locations -->
```http
GET /api/locations
```
```json
// 200
[
  {
    "code": "FRA",
    "name": "Frankfurt Airport",
    "city": "Frankfurt"
  },
  {
    "code": "MUC",
    "name": "Munich Airport",
    "city": "Munich"
  },
  {
    "code": "BER",
    "name": "Berlin Brandenburg Airport",
    "city": "Berlin"
  },
  {
    "code": "AMS",
    "name": "Amsterdam Schiphol",
    "city": "Amsterdam"
  }
]
```
<!-- /ex -->

### `GET /availability`

Vehicle classes for a trip, with prices after season, length and loyalty.

| Query | Type | Required | Notes |
|---|---|---|---|
| `pickup` | string | ✓ | Location code |
| `dropoff` | string | ✓ | Location code; same as `pickup` for a round trip |
| `from`, `to` | local date-time | ✓ | `to` must be after `from` |
| `driverAge` | integer | ✓ | ≥ 21 |

Response fields per class: `available` (0 means sold out; the UI offers "tell me if one frees up"), `perDay`, `rentalTotal`, `oneWayFee`, and an optional `badge` (`best` / `scarce`). `facets` drives the filter counts.

<!-- ex:availability -->
```http
GET /api/availability?pickup=FRA&dropoff=MUC&from=2026-10-16T10:00&to=2026-10-20T10:00&driverAge=35
```
```json
// 200
{
  "currency": "EUR",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  },
  "days": 4,
  "classes": [
    {
      "id": "compact",
      "name": "Compact",
      "exampleModel": "Volkswagen Golf",
      "imageUrl": "/cars/golf.jpg",
      "seats": 5,
      "bags": 2,
      "transmission": "Automatic",
      "power": "gas",
      "efficiency": "Petrol · 6.9 L/100 km",
      "available": 22,
      "perDay": 39.5,
      "rentalTotal": 158,
      "oneWayFee": 95
    },
    {
      "id": "midsize",
      "name": "Midsize",
      "exampleModel": "Tesla Model 3",
      "imageUrl": "/cars/model3.jpg",
      "seats": 5,
      "bags": 2,
      "transmission": "Automatic",
      "power": "electric",
      "efficiency": "Electric · 438 km",
      "available": 9,
      "perDay": 54.55,
      "rentalTotal": 218.2,
      "oneWayFee": 95
    },
    "… 4 more"
  ],
  "facets": {
    "power": {
      "gas": 30,
      "hybrid": 14,
      "electric": 9
    },
    "pickupPoint": [
      {
        "id": "shuttle",
        "label": "Terminal shuttle",
        "count": 48
      },
      {
        "id": "walk",
        "label": "Walk to the lot",
        "count": 5
      }
    ]
  }
}
```
<!-- /ex -->

### `GET /catalog`

Protection tiers, add-ons and the policy texts shown on the review page.

<!-- ex:catalog -->
```http
GET /api/catalog
```
```json
// 200
{
  "protections": [
    {
      "id": "basic",
      "name": "Basic",
      "description": "Third-party liability only. You pay up to €2,500 for damage.",
      "perDay": 0
    },
    {
      "id": "standard",
      "name": "Standard",
      "description": "Collision damage waiver. You pay up to €500.",
      "perDay": 16
    },
    {
      "id": "full",
      "name": "Full cover",
      "description": "Zero deductible, glass and tires, roadside assistance.",
      "perDay": 28
    }
  ],
  "addons": [
    {
      "id": "gps",
      "name": "GPS navigation",
      "description": "Offline maps, lane guidance",
      "perDay": 9
    },
    {
      "id": "child_seat",
      "name": "Child seat",
      "description": "Forward-facing, ages 1–4",
      "perDay": 12
    },
    {
      "id": "extra_driver",
      "name": "Additional driver",
      "description": "Must pass the same checks",
      "perDay": 15
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ]
}
```
<!-- /ex -->

### `POST /quotes`

Prices one configuration. Called on every change on the Extras page and again on Review. Returns the lines in pipeline order; the UI shows them word for word.

| Body | Type | Notes |
|---|---|---|
| `trip` | TripQuery | Same shape as the availability query |
| `classId` | string | `compact` `midsize` `suv` `premium` `minivan` `convertible` |
| `protectionId` | string | `basic` `standard` `full` |
| `addonIds` | string[] | `gps` `child_seat` `extra_driver` |

<!-- ex:quote -->
```http
POST /api/quotes
Content-Type: application/json

{
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  },
  "classId": "suv",
  "protectionId": "full",
  "addonIds": [
    "gps"
  ]
}
```
```json
// 200
{
  "quoteId": "Q-PY3YT8",
  "currency": "EUR",
  "lines": [
    {
      "pluginId": "base",
      "label": "SUV for 4 days",
      "detail": "€64 a day",
      "amount": 256,
      "kind": "base",
      "runningTotal": 256
    },
    {
      "pluginId": "season",
      "label": "Autumn shoulder season, prices are 10% higher",
      "amount": 25.6,
      "kind": "multiplier",
      "detail": "×1.10",
      "runningTotal": 281.6
    },
    {
      "pluginId": "length",
      "label": "Trips of 3–6 days get 5% off",
      "amount": -14.08,
      "kind": "multiplier",
      "detail": "×0.95",
      "runningTotal": 267.52
    },
    {
      "pluginId": "loyalty",
      "label": "You’re Gold, so you save 10%",
      "amount": -26.75,
      "kind": "multiplier",
      "detail": "×0.90",
      "runningTotal": 240.77
    },
    {
      "pluginId": "young",
      "label": "Young driver fee",
      "detail": "Skipped · age 35",
      "amount": 0,
      "kind": "skipped",
      "runningTotal": 240.77
    },
    {
      "pluginId": "oneway",
      "label": "Dropping off in Munich",
      "detail": "One-way fee",
      "amount": 95,
      "kind": "fee",
      "runningTotal": 335.77
    },
    {
      "pluginId": "addons",
      "label": "GPS navigation",
      "detail": "€9 a day",
      "amount": 36,
      "kind": "addon",
      "runningTotal": 371.77
    },
    {
      "pluginId": "addons",
      "label": "Full cover protection",
      "detail": "€28 a day",
      "amount": 112,
      "kind": "addon",
      "runningTotal": 483.77
    },
    {
      "pluginId": "tax",
      "label": "Taxes and airport fees",
      "detail": "11.5%",
      "amount": 55.63,
      "kind": "tax",
      "runningTotal": 539.4
    }
  ],
  "total": 539.4,
  "dueNow": 0,
  "cardHold": 300,
  "freeCancelUntil": "2026-10-15T10:00"
}
```
<!-- /ex -->

### `POST /eligibility`

Body: `{ driver, trip }`. A 200 with `eligible: false` is a normal answer, not an error. 422 is only for missing or malformed fields.

<!-- ex:eligibility_ok -->
```http
POST /api/eligibility
Content-Type: application/json

{
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  }
}
```
```json
// 200
{
  "eligible": true,
  "checks": [
    {
      "id": "age",
      "title": "Age",
      "status": "pass",
      "detail": "25 or older, so no young-driver fee"
    },
    {
      "id": "license",
      "title": "Driver’s license",
      "status": "pass",
      "detail": "Germany · valid until 2029-03"
    },
    {
      "id": "history",
      "title": "Rental history",
      "status": "pass",
      "detail": "No issues on record"
    },
    {
      "id": "payment",
      "title": "Payment card",
      "status": "pass",
      "detail": "Visa ending 4417 can cover the €300 hold"
    }
  ]
}
```
<!-- /ex -->

Not eligible (license expired before pick-up):

<!-- ex:eligibility_fail -->
```http
POST /api/eligibility
Content-Type: application/json

{
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2026-09"
  },
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  }
}
```
```json
// 200
{
  "eligible": false,
  "checks": [
    {
      "id": "age",
      "title": "Age",
      "status": "pass",
      "detail": "25 or older, so no young-driver fee"
    },
    {
      "id": "license",
      "title": "Driver’s license",
      "status": "fail",
      "detail": "Expired in 2026-09"
    },
    {
      "id": "history",
      "title": "Rental history",
      "status": "pass",
      "detail": "No issues on record"
    },
    {
      "id": "payment",
      "title": "Payment card",
      "status": "pass",
      "detail": "Visa ending 4417 can cover the €300 hold"
    }
  ],
  "heldUntil": "2026-10-15T10:00",
  "headline": "We couldn’t confirm your license yet",
  "explanation": "The license on file has expired. That’s usually just a renewal that hasn’t reached us. Pick whichever of these is easiest. Your car and price stay the same.",
  "fixes": [
    {
      "id": "upload_license",
      "label": "Upload your renewed license",
      "description": "A photo of the new card or the paper extension works. Takes about 2 minutes.",
      "cta": "Upload photo"
    },
    {
      "id": "change_driver",
      "label": "Let someone else drive",
      "description": "Swap the main driver to another person aged 21+. The price stays the same.",
      "cta": "Change driver"
    },
    {
      "id": "call",
      "label": "Talk to a person",
      "description": "Our team can check it by phone, every day 6:00–23:00.",
      "cta": "Call +49 69 5550 0199"
    }
  ]
}
```
<!-- /ex -->

Malformed input:

<!-- ex:eligibility_422 -->
```http
POST /api/eligibility
Content-Type: application/json

{
  "driver": {
    "firstName": "",
    "lastName": "Reyes",
    "dateOfBirth": "12/04/1991",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  }
}
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "A few details are missing.",
    "fields": {
      "firstName": "Enter the first name on the license.",
      "dateOfBirth": "Use the format YYYY-MM-DD."
    }
  }
}
```
<!-- /ex -->

### `POST /bookings`

Reserves the car. The server must **re-run pricing and eligibility**. Never trust the client's numbers. `quoteId` identifies the quote the customer saw.

| Body | Notes |
|---|---|
| `trip`, `classId`, `protectionId`, `addonIds` | As in `/quotes` |
| `quoteId` | From the last `/quotes` response |
| `driver` | `firstName`, `lastName`, `dateOfBirth`, `phone`, `licenseNumber`, `licenseRegion`, `licenseExpiry` |
| `acceptedTerms` | Must be `true` |

Returns **201** with the full `Booking`. The UI then navigates to `/bookings/{ref}?new=1`.

<!-- ex:booking_create -->
```http
POST /api/bookings
Content-Type: application/json

{
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  },
  "classId": "suv",
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quoteId": "Q-8F2K1A",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "acceptedTerms": true
}
```
```json
// 201
{
  "ref": "RM-48301",
  "status": "reserved",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35,
    "pickupName": "Frankfurt Airport",
    "dropoffName": "Munich Airport",
    "pickupCity": "Frankfurt",
    "dropoffCity": "Munich"
  },
  "vehicleClass": {
    "id": "suv",
    "name": "SUV",
    "exampleModel": "Toyota RAV4",
    "imageUrl": "/cars/rav4.jpg",
    "seats": 5,
    "bags": 4,
    "transmission": "Automatic",
    "power": "hybrid",
    "efficiency": "Hybrid · 6.0 L/100 km",
    "available": 14,
    "perDay": 60.19,
    "rentalTotal": 240.77,
    "oneWayFee": 0
  },
  "unit": "FRA-0142",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quote": {
    "quoteId": "Q-69YR1Z",
    "currency": "EUR",
    "lines": [
      {
        "pluginId": "base",
        "label": "SUV for 4 days",
        "detail": "€64 a day",
        "amount": 256,
        "kind": "base",
        "runningTotal": 256
      },
      {
        "pluginId": "season",
        "label": "Autumn shoulder season, prices are 10% higher",
        "amount": 25.6,
        "kind": "multiplier",
        "detail": "×1.10",
        "runningTotal": 281.6
      },
      {
        "pluginId": "length",
        "label": "Trips of 3–6 days get 5% off",
        "amount": -14.08,
        "kind": "multiplier",
        "detail": "×0.95",
        "runningTotal": 267.52
      },
      {
        "pluginId": "loyalty",
        "label": "You’re Gold, so you save 10%",
        "amount": -26.75,
        "kind": "multiplier",
        "detail": "×0.90",
        "runningTotal": 240.77
      },
      {
        "pluginId": "young",
        "label": "Young driver fee",
        "detail": "Skipped · age 35",
        "amount": 0,
        "kind": "skipped",
        "runningTotal": 240.77
      },
      {
        "pluginId": "oneway",
        "label": "Dropping off in Munich",
        "detail": "One-way fee",
        "amount": 95,
        "kind": "fee",
        "runningTotal": 335.77
      },
      {
        "pluginId": "addons",
        "label": "GPS navigation",
        "detail": "€9 a day",
        "amount": 36,
        "kind": "addon",
        "runningTotal": 371.77
      },
      {
        "pluginId": "addons",
        "label": "Full cover protection",
        "detail": "€28 a day",
        "amount": 112,
        "kind": "addon",
        "runningTotal": 483.77
      },
      {
        "pluginId": "tax",
        "label": "Taxes and airport fees",
        "detail": "11.5%",
        "amount": 55.63,
        "kind": "tax",
        "runningTotal": 539.4
      }
    ],
    "total": 539.4,
    "dueNow": 0,
    "cardHold": 300,
    "freeCancelUntil": "2026-10-15T10:00"
  },
  "timeline": [
    {
      "id": "reserved",
      "label": "Reserved",
      "detail": "Confirmed",
      "state": "done"
    },
    {
      "id": "picked_up",
      "label": "Picked up",
      "detail": "Fri 16 Oct, 10:00",
      "state": "current"
    },
    {
      "id": "on_road",
      "label": "On the road",
      "detail": "4 days",
      "state": "todo"
    },
    {
      "id": "returned",
      "label": "Returned",
      "detail": "Tue 20 Oct, 10:00 · MUC",
      "state": "todo"
    },
    {
      "id": "closed",
      "label": "Closed",
      "detail": "Hold released",
      "state": "todo"
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ],
  "pickupPoint": "Terminal shuttle, stop 4"
}
```
<!-- /ex -->

Terms not accepted:

<!-- ex:booking_create_422 -->
```http
POST /api/bookings
Content-Type: application/json

{
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  },
  "classId": "suv",
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quoteId": "Q-8F2K1A",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "acceptedTerms": false
}
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "Please accept the rental terms.",
    "fields": {
      "acceptedTerms": "Tick the box to accept the terms."
    }
  }
}
```
<!-- /ex -->

Driver not eligible:

<!-- ex:booking_create_409 -->
```http
POST /api/bookings
Content-Type: application/json

{
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35
  },
  "classId": "suv",
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quoteId": "Q-8F2K1A",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2026-09"
  },
  "acceptedTerms": true
}
```
```json
// 409
{
  "error": {
    "code": "not_eligible",
    "message": "We couldn’t confirm your license yet"
  }
}
```
<!-- /ex -->

### `GET /bookings/{ref}`

<!-- ex:booking_get -->
```http
GET /api/bookings/RM-48213
```
```json
// 200
{
  "ref": "RM-48213",
  "status": "reserved",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35,
    "pickupName": "Frankfurt Airport",
    "dropoffName": "Munich Airport",
    "pickupCity": "Frankfurt",
    "dropoffCity": "Munich"
  },
  "vehicleClass": {
    "id": "suv",
    "name": "SUV",
    "exampleModel": "Toyota RAV4",
    "imageUrl": "/cars/rav4.jpg",
    "seats": 5,
    "bags": 4,
    "transmission": "Automatic",
    "power": "hybrid",
    "efficiency": "Hybrid · 6.0 L/100 km",
    "available": 14,
    "perDay": 60.19,
    "rentalTotal": 240.77,
    "oneWayFee": 0
  },
  "unit": "FRA-0142",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quote": {
    "quoteId": "Q-BJU7WX",
    "currency": "EUR",
    "lines": [
      {
        "pluginId": "base",
        "label": "SUV for 4 days",
        "detail": "€64 a day",
        "amount": 256,
        "kind": "base",
        "runningTotal": 256
      },
      {
        "pluginId": "season",
        "label": "Autumn shoulder season, prices are 10% higher",
        "amount": 25.6,
        "kind": "multiplier",
        "detail": "×1.10",
        "runningTotal": 281.6
      },
      {
        "pluginId": "length",
        "label": "Trips of 3–6 days get 5% off",
        "amount": -14.08,
        "kind": "multiplier",
        "detail": "×0.95",
        "runningTotal": 267.52
      },
      {
        "pluginId": "loyalty",
        "label": "You’re Gold, so you save 10%",
        "amount": -26.75,
        "kind": "multiplier",
        "detail": "×0.90",
        "runningTotal": 240.77
      },
      {
        "pluginId": "young",
        "label": "Young driver fee",
        "detail": "Skipped · age 35",
        "amount": 0,
        "kind": "skipped",
        "runningTotal": 240.77
      },
      {
        "pluginId": "oneway",
        "label": "Dropping off in Munich",
        "detail": "One-way fee",
        "amount": 95,
        "kind": "fee",
        "runningTotal": 335.77
      },
      {
        "pluginId": "addons",
        "label": "GPS navigation",
        "detail": "€9 a day",
        "amount": 36,
        "kind": "addon",
        "runningTotal": 371.77
      },
      {
        "pluginId": "addons",
        "label": "Full cover protection",
        "detail": "€28 a day",
        "amount": 112,
        "kind": "addon",
        "runningTotal": 483.77
      },
      {
        "pluginId": "tax",
        "label": "Taxes and airport fees",
        "detail": "11.5%",
        "amount": 55.63,
        "kind": "tax",
        "runningTotal": 539.4
      }
    ],
    "total": 539.4,
    "dueNow": 0,
    "cardHold": 300,
    "freeCancelUntil": "2026-10-15T10:00"
  },
  "timeline": [
    {
      "id": "reserved",
      "label": "Reserved",
      "detail": "Confirmed",
      "state": "done"
    },
    {
      "id": "picked_up",
      "label": "Picked up",
      "detail": "Fri 16 Oct, 10:00",
      "state": "current"
    },
    {
      "id": "on_road",
      "label": "On the road",
      "detail": "4 days",
      "state": "todo"
    },
    {
      "id": "returned",
      "label": "Returned",
      "detail": "Tue 20 Oct, 10:00 · MUC",
      "state": "todo"
    },
    {
      "id": "closed",
      "label": "Closed",
      "detail": "Hold released",
      "state": "todo"
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ],
  "pickupPoint": "Terminal shuttle, stop 4"
}
```
<!-- /ex -->

<!-- ex:booking_404 -->
```http
GET /api/bookings/RM-00000
```
```json
// 404
{
  "error": {
    "code": "not_found",
    "message": "Booking not found"
  }
}
```
<!-- /ex -->

### `PATCH /bookings/{ref}`

Changes add-ons, protection or the return time before pick-up. Send only the fields that change. The response is the whole booking with a recalculated `quote`.

| Body | Notes |
|---|---|
| `addonIds` | Full new list, not a diff |
| `protectionId` | `basic` `standard` `full` |
| `to` | New return time; 422 with `fields.to` if it isn't after `from` |

<!-- ex:booking_patch -->
```http
PATCH /api/bookings/RM-48301
Content-Type: application/json

{
  "addonIds": [
    "gps",
    "child_seat"
  ]
}
```
```json
// 200
{
  "ref": "RM-48301",
  "status": "reserved",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35,
    "pickupName": "Frankfurt Airport",
    "dropoffName": "Munich Airport",
    "pickupCity": "Frankfurt",
    "dropoffCity": "Munich"
  },
  "vehicleClass": {
    "id": "suv",
    "name": "SUV",
    "exampleModel": "Toyota RAV4",
    "imageUrl": "/cars/rav4.jpg",
    "seats": 5,
    "bags": 4,
    "transmission": "Automatic",
    "power": "hybrid",
    "efficiency": "Hybrid · 6.0 L/100 km",
    "available": 14,
    "perDay": 60.19,
    "rentalTotal": 240.77,
    "oneWayFee": 0
  },
  "unit": "FRA-0142",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "protectionId": "full",
  "addonIds": [
    "gps",
    "child_seat"
  ],
  "quote": {
    "quoteId": "Q-357RUD",
    "currency": "EUR",
    "lines": [
      {
        "pluginId": "base",
        "label": "SUV for 4 days",
        "detail": "€64 a day",
        "amount": 256,
        "kind": "base",
        "runningTotal": 256
      },
      {
        "pluginId": "season",
        "label": "Autumn shoulder season, prices are 10% higher",
        "amount": 25.6,
        "kind": "multiplier",
        "detail": "×1.10",
        "runningTotal": 281.6
      },
      {
        "pluginId": "length",
        "label": "Trips of 3–6 days get 5% off",
        "amount": -14.08,
        "kind": "multiplier",
        "detail": "×0.95",
        "runningTotal": 267.52
      },
      {
        "pluginId": "loyalty",
        "label": "You’re Gold, so you save 10%",
        "amount": -26.75,
        "kind": "multiplier",
        "detail": "×0.90",
        "runningTotal": 240.77
      },
      {
        "pluginId": "young",
        "label": "Young driver fee",
        "detail": "Skipped · age 35",
        "amount": 0,
        "kind": "skipped",
        "runningTotal": 240.77
      },
      {
        "pluginId": "oneway",
        "label": "Dropping off in Munich",
        "detail": "One-way fee",
        "amount": 95,
        "kind": "fee",
        "runningTotal": 335.77
      },
      {
        "pluginId": "addons",
        "label": "GPS navigation",
        "detail": "€9 a day",
        "amount": 36,
        "kind": "addon",
        "runningTotal": 371.77
      },
      {
        "pluginId": "addons",
        "label": "Child seat",
        "detail": "€12 a day",
        "amount": 48,
        "kind": "addon",
        "runningTotal": 419.77
      },
      {
        "pluginId": "addons",
        "label": "Full cover protection",
        "detail": "€28 a day",
        "amount": 112,
        "kind": "addon",
        "runningTotal": 531.77
      },
      {
        "pluginId": "tax",
        "label": "Taxes and airport fees",
        "detail": "11.5%",
        "amount": 61.15,
        "kind": "tax",
        "runningTotal": 592.92
      }
    ],
    "total": 592.92,
    "dueNow": 0,
    "cardHold": 300,
    "freeCancelUntil": "2026-10-15T10:00"
  },
  "timeline": [
    {
      "id": "reserved",
      "label": "Reserved",
      "detail": "Confirmed",
      "state": "done"
    },
    {
      "id": "picked_up",
      "label": "Picked up",
      "detail": "Fri 16 Oct, 10:00",
      "state": "current"
    },
    {
      "id": "on_road",
      "label": "On the road",
      "detail": "4 days",
      "state": "todo"
    },
    {
      "id": "returned",
      "label": "Returned",
      "detail": "Tue 20 Oct, 10:00 · MUC",
      "state": "todo"
    },
    {
      "id": "closed",
      "label": "Closed",
      "detail": "Hold released",
      "state": "todo"
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ],
  "pickupPoint": "Terminal shuttle, stop 4"
}
```
<!-- /ex -->

### `POST /bookings/{ref}/cancel`

Free until `quote.freeCancelUntil`. Returns the booking with `status: "cancelled"`.

<!-- ex:booking_cancel -->
```http
POST /api/bookings/RM-48301/cancel
```
```json
// 200
{
  "ref": "RM-48301",
  "status": "cancelled",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35,
    "pickupName": "Frankfurt Airport",
    "dropoffName": "Munich Airport",
    "pickupCity": "Frankfurt",
    "dropoffCity": "Munich"
  },
  "vehicleClass": {
    "id": "suv",
    "name": "SUV",
    "exampleModel": "Toyota RAV4",
    "imageUrl": "/cars/rav4.jpg",
    "seats": 5,
    "bags": 4,
    "transmission": "Automatic",
    "power": "hybrid",
    "efficiency": "Hybrid · 6.0 L/100 km",
    "available": 14,
    "perDay": 60.19,
    "rentalTotal": 240.77,
    "oneWayFee": 0
  },
  "unit": "FRA-0142",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "protectionId": "full",
  "addonIds": [
    "gps",
    "child_seat"
  ],
  "quote": {
    "quoteId": "Q-357RUD",
    "currency": "EUR",
    "lines": [
      {
        "pluginId": "base",
        "label": "SUV for 4 days",
        "detail": "€64 a day",
        "amount": 256,
        "kind": "base",
        "runningTotal": 256
      },
      {
        "pluginId": "season",
        "label": "Autumn shoulder season, prices are 10% higher",
        "amount": 25.6,
        "kind": "multiplier",
        "detail": "×1.10",
        "runningTotal": 281.6
      },
      {
        "pluginId": "length",
        "label": "Trips of 3–6 days get 5% off",
        "amount": -14.08,
        "kind": "multiplier",
        "detail": "×0.95",
        "runningTotal": 267.52
      },
      {
        "pluginId": "loyalty",
        "label": "You’re Gold, so you save 10%",
        "amount": -26.75,
        "kind": "multiplier",
        "detail": "×0.90",
        "runningTotal": 240.77
      },
      {
        "pluginId": "young",
        "label": "Young driver fee",
        "detail": "Skipped · age 35",
        "amount": 0,
        "kind": "skipped",
        "runningTotal": 240.77
      },
      {
        "pluginId": "oneway",
        "label": "Dropping off in Munich",
        "detail": "One-way fee",
        "amount": 95,
        "kind": "fee",
        "runningTotal": 335.77
      },
      {
        "pluginId": "addons",
        "label": "GPS navigation",
        "detail": "€9 a day",
        "amount": 36,
        "kind": "addon",
        "runningTotal": 371.77
      },
      {
        "pluginId": "addons",
        "label": "Child seat",
        "detail": "€12 a day",
        "amount": 48,
        "kind": "addon",
        "runningTotal": 419.77
      },
      {
        "pluginId": "addons",
        "label": "Full cover protection",
        "detail": "€28 a day",
        "amount": 112,
        "kind": "addon",
        "runningTotal": 531.77
      },
      {
        "pluginId": "tax",
        "label": "Taxes and airport fees",
        "detail": "11.5%",
        "amount": 61.15,
        "kind": "tax",
        "runningTotal": 592.92
      }
    ],
    "total": 592.92,
    "dueNow": 0,
    "cardHold": 300,
    "freeCancelUntil": "2026-10-15T10:00"
  },
  "timeline": [
    {
      "id": "reserved",
      "label": "Reserved",
      "detail": "Confirmed",
      "state": "current"
    },
    {
      "id": "picked_up",
      "label": "Picked up",
      "detail": "Fri 16 Oct, 10:00",
      "state": "todo"
    },
    {
      "id": "on_road",
      "label": "On the road",
      "detail": "4 days",
      "state": "todo"
    },
    {
      "id": "returned",
      "label": "Returned",
      "detail": "Tue 20 Oct, 10:00 · MUC",
      "state": "todo"
    },
    {
      "id": "closed",
      "label": "Closed",
      "detail": "Hold released",
      "state": "todo"
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ],
  "pickupPoint": "Terminal shuttle, stop 4"
}
```
<!-- /ex -->

---

## 5. Staff · fleet

### `GET /staff/fleet`

| Query | Notes |
|---|---|
| `location` | ✓ Branch code |
| `status` | Optional filter |
| `classId` | Optional filter |
| `search` | Matches unit, plate or model, case-insensitive |

`counts` always covers the whole branch, ignoring filters, so the column headers stay correct.

<!-- ex:fleet -->
```http
GET /api/staff/fleet?location=FRA&search=rav4
```
```json
// 200
{
  "location": {
    "code": "FRA",
    "name": "Frankfurt Airport",
    "city": "Frankfurt"
  },
  "counts": {
    "available": 38,
    "reserved": 12,
    "on_rent": 61,
    "maintenance": 7,
    "retired": 2
  },
  "vehicles": [
    {
      "unit": "FRA-0142",
      "model": "Toyota RAV4",
      "year": 2025,
      "classId": "suv",
      "className": "SUV",
      "plate": "F-RM 214",
      "status": "available",
      "note": "Lot B · Bay 14",
      "odometer": 12408,
      "imageUrl": "/cars/rav4.jpg",
      "electric": false
    },
    {
      "unit": "FRA-0098",
      "model": "Toyota RAV4",
      "year": 2024,
      "classId": "suv",
      "className": "SUV",
      "plate": "F-KX 97",
      "status": "on_rent",
      "note": "Due back Oct 17 · FRA",
      "odometer": 27751,
      "imageUrl": "/cars/rav4.jpg",
      "electric": false
    },
    "… 18 more"
  ]
}
```
<!-- /ex -->

### `GET /staff/fleet/{unit}`

Vehicle detail. `repair` is present while the car is in maintenance.

<!-- ex:vehicle -->
```http
GET /api/staff/fleet/FRA-0019
```
```json
// 200
{
  "unit": "FRA-0019",
  "model": "Toyota Sienna",
  "year": 2023,
  "classId": "minivan",
  "className": "Minivan",
  "plate": "F-ZL 730",
  "status": "maintenance",
  "note": "Brake pads · ready Oct 17",
  "odometer": 41870,
  "imageUrl": "/cars/sienna.jpg",
  "electric": false,
  "vin": "5TDYRKEC3PS100019",
  "homeSpot": "Lot A · Bay 9",
  "nextService": "Service B at 45,000 km",
  "repair": {
    "id": "R-2291",
    "readyBy": "Sat, Oct 17",
    "note": "Shop note: rotors are fine, pads only. Parts cost €86, labour 1.2 h.",
    "steps": [
      {
        "label": "Reported at return inspection",
        "detail": "Oct 14 · 16:20 · Ana K.",
        "state": "done"
      },
      {
        "label": "Taken off the booking calendar",
        "detail": "Oct 14 · 16:21 · automatic",
        "state": "done"
      },
      {
        "label": "1 booking moved to another car",
        "detail": "Oct 14 · 16:25 · Ana K.",
        "state": "done"
      },
      "… 3 more"
    ]
  },
  "history": [
    {
      "date": "Oct 14",
      "title": "Return inspection",
      "detail": "Issue found, repair ticket opened"
    },
    {
      "date": "Oct 9–14",
      "title": "RM-47730 · P. Natarajan",
      "detail": "FRA → FRA · 5 days"
    },
    "… 2 more"
  ]
}
```
<!-- /ex -->

### `PATCH /staff/fleet/{unit}/status`

Body: `{ status, reason? }`. The UI updates optimistically and rolls back on any error.

<!-- ex:vehicle_status -->
```http
PATCH /api/staff/fleet/FRA-0203/status
Content-Type: application/json

{
  "status": "reserved"
}
```
```json
// 200
{
  "unit": "FRA-0203",
  "model": "BMW 5 Series",
  "year": 2025,
  "classId": "premium",
  "className": "Premium",
  "plate": "F-MB 87",
  "status": "reserved",
  "note": "Lot A · Bay 3",
  "odometer": 6215,
  "imageUrl": "/cars/bmw5.jpg",
  "electric": false
}
```
<!-- /ex -->

<!-- ex:vehicle_status_422 -->
```http
PATCH /api/staff/fleet/FRA-0156/status
Content-Type: application/json

{
  "status": "maintenance"
}
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "Say what needs fixing.",
    "fields": {
      "reason": "Describe the issue for the shop."
    }
  }
}
```
<!-- /ex -->

<!-- ex:vehicle_status_409 -->
```http
PATCH /api/staff/fleet/FRA-0087/status
Content-Type: application/json

{
  "status": "available"
}
```
```json
// 409
{
  "error": {
    "code": "conflict",
    "message": "FRA-0087 is still on rent. Check it in through Bookings first."
  }
}
```
<!-- /ex -->

### `GET /staff/vin/{vin}`

Decodes a VIN to prefill the add-car form. A VIN is 17 characters, without I, O or Q.

<!-- ex:vin -->
```http
GET /api/staff/vin/JTMEWRFV5SD041187
```
```json
// 200
{
  "vin": "JTMEWRFV5SD041187",
  "model": "Toyota RAV4 Hybrid XLE",
  "year": 2025,
  "suggestedClassId": "suv",
  "seats": 5,
  "bags": 4,
  "imageUrl": "/cars/rav4.jpg"
}
```
<!-- /ex -->

### `POST /staff/fleet`

Adds a car. `availableImmediately: false` puts it in maintenance with an intake inspection. Plates must be unique (422 `fields.plate`).

<!-- ex:vehicle_create -->
```http
POST /api/staff/fleet
Content-Type: application/json

{
  "vin": "JTMEWRFV5SD041187",
  "classId": "suv",
  "plate": "F-LT 662",
  "homeSpot": "Lot B · Bay 21",
  "odometer": 18,
  "availableImmediately": false
}
```
```json
// 201
{
  "unit": "FRA-0520",
  "model": "Toyota RAV4",
  "year": 2025,
  "classId": "suv",
  "className": "SUV",
  "plate": "F-LT 662",
  "status": "maintenance",
  "note": "Intake inspection",
  "odometer": 18,
  "imageUrl": "/cars/rav4.jpg",
  "electric": false
}
```
<!-- /ex -->

---

## 6. Staff · customers

### `GET /staff/customers`

Query: `search` (matches the name). Each customer has the four check results and an overall `result`: `eligible`, `review` or `blocked`.

<!-- ex:customers -->
```http
GET /api/staff/customers?search=dana
```
```json
// 200
[
  {
    "id": "c4",
    "name": "Dana Whitfield",
    "tier": "blue",
    "since": "2023",
    "rentals": 10,
    "checks": {
      "license": {
        "status": "pass",
        "label": "DE · to 2027"
      },
      "age": {
        "status": "pass",
        "label": "38"
      },
      "history": {
        "status": "fail",
        "label": "Blocked"
      },
      "payment": {
        "status": "fail",
        "label": "Declined ×2"
      }
    },
    "result": "blocked",
    "audit": [
      {
        "at": "Oct 3 · 09:12",
        "by": "System",
        "text": "Card declined twice at FRA counter"
      },
      {
        "at": "Jun 18 · 14:40",
        "by": "Ana K., FRA",
        "text": "Blocked: unpaid damage €1,240 on RM-39021"
      },
      "… 1 more"
    ],
    "blockReason": "€1,240 in damage on RM-39021 is still unpaid. Bookings are refused until it’s settled or a manager lifts the block."
  }
]
```
<!-- /ex -->

### `POST /staff/customers/{id}/unblock`

Body: `{ note }`, at least 10 characters. Moves the customer to `review` and appends to `audit`. Should require a manager role (see §9).

<!-- ex:unblock -->
```http
POST /api/staff/customers/c4/unblock
Content-Type: application/json

{
  "note": "Damage paid in full on Oct 5, receipt R-118."
}
```
```json
// 200
{
  "id": "c4",
  "name": "Dana Whitfield",
  "tier": "blue",
  "since": "2023",
  "rentals": 10,
  "checks": {
    "license": {
      "status": "pass",
      "label": "DE · to 2027"
    },
    "age": {
      "status": "pass",
      "label": "38"
    },
    "history": {
      "status": "warn",
      "label": "Block lifted"
    },
    "payment": {
      "status": "fail",
      "label": "Declined ×2"
    }
  },
  "result": "review",
  "audit": [
    {
      "at": "Just now",
      "by": "You",
      "text": "Block lifted: Damage paid in full on Oct 5, receipt R-118."
    },
    {
      "at": "Oct 3 · 09:12",
      "by": "System",
      "text": "Card declined twice at FRA counter"
    },
    "… 2 more"
  ],
  "blockReason": "€1,240 in damage on RM-39021 is still unpaid. Bookings are refused until it’s settled or a manager lifts the block."
}
```
<!-- /ex -->

<!-- ex:unblock_422 -->
```http
POST /api/staff/customers/c4/unblock
Content-Type: application/json

{
  "note": "ok"
}
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "Add a note of at least 10 characters.",
    "fields": {
      "note": "Explain why the block is lifted."
    }
  }
}
```
<!-- /ex -->

---

## 7. Staff · pricing

### `GET /staff/pricing/plugins`

The pipeline in execution order.

<!-- ex:plugins -->
```http
GET /api/staff/pricing/plugins
```
```json
// 200
[
  {
    "id": "base",
    "name": "Class base rate",
    "kind": "base",
    "summary": "Compact €42 → Convertible €88 a day",
    "enabled": true,
    "draft": false
  },
  {
    "id": "season",
    "name": "Season calendar",
    "kind": "multiplier",
    "summary": "5 bands · 0.90 to 1.30",
    "enabled": true,
    "draft": false
  },
  {
    "id": "length",
    "name": "Rental length tiers",
    "kind": "multiplier",
    "summary": "3–6 days ×0.95 · 7+ days ×0.85",
    "enabled": true,
    "draft": false
  },
  {
    "id": "loyalty",
    "name": "Loyalty tier",
    "kind": "multiplier",
    "summary": "Silver ×0.95 · Gold ×0.90",
    "enabled": true,
    "draft": false
  },
  {
    "id": "young",
    "name": "Young driver",
    "kind": "per_day",
    "summary": "Ages 21–24 · +€25 a day",
    "enabled": true,
    "draft": false
  },
  {
    "id": "oneway",
    "name": "One-way drop-off",
    "kind": "fee",
    "summary": "Route table · 8 routes",
    "enabled": true,
    "draft": false
  },
  {
    "id": "addons",
    "name": "Add-ons & protection",
    "kind": "per_day",
    "summary": "GPS, seats, drivers, 3 cover tiers",
    "enabled": true,
    "draft": false
  },
  {
    "id": "tax",
    "name": "Taxes & airport fees",
    "kind": "tax",
    "summary": "By pick-up branch · FRA 11.5%",
    "enabled": true,
    "draft": false
  },
  {
    "id": "flash",
    "name": "Weekend flash sale",
    "kind": "multiplier",
    "summary": "Draft · Fri–Sun ×0.85",
    "enabled": false,
    "draft": true
  }
]
```
<!-- /ex -->

### `PUT /staff/pricing/plugins`

Body: `{ plugins: [{ id, enabled }] }` in the new order. Publishes immediately; new quotes use it. Rejects a pipeline where `base` isn't first or an enabled plug-in follows `tax`.

<!-- ex:plugins_put_422 -->
```http
PUT /api/staff/pricing/plugins
Content-Type: application/json

{
  "plugins": [
    {
      "id": "season",
      "enabled": true
    },
    {
      "id": "base",
      "enabled": true
    }
  ]
}
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "Class base rate has to run first.",
    "fields": {
      "order": "Move “Class base rate” back to the top."
    }
  }
}
```
<!-- /ex -->

### `GET` / `PUT /staff/pricing/plugins/season/bands`

Season bands for the `season` plug-in. `start` and `end` are `MM-DD`, and a band may wrap the new year (Nov 21 – Jan 5). PUT replaces all bands; each multiplier must be 0.50–2.00 (422 keyed by band id).

<!-- ex:seasons -->
```http
GET /api/staff/pricing/plugins/season/bands
```
```json
// 200
[
  {
    "id": "s1",
    "name": "Winter",
    "start": "01-06",
    "end": "03-14",
    "multiplier": 0.9
  },
  {
    "id": "s2",
    "name": "Spring break",
    "start": "03-15",
    "end": "04-12",
    "multiplier": 1.15
  },
  {
    "id": "s3",
    "name": "Summer",
    "start": "06-01",
    "end": "08-31",
    "multiplier": 1.25
  },
  {
    "id": "s4",
    "name": "Autumn shoulder",
    "start": "09-01",
    "end": "11-20",
    "multiplier": 1.1
  },
  {
    "id": "s5",
    "name": "Holidays",
    "start": "11-21",
    "end": "01-05",
    "multiplier": 1.3
  }
]
```
<!-- /ex -->

### `POST /staff/pricing/simulate`

Same body as `/quotes` plus `tier`. Unlike the customer view, the staff simulator shows `skipped` lines.

<!-- ex:simulate -->
```http
POST /api/staff/pricing/simulate
Content-Type: application/json

{
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 22
  },
  "classId": "suv",
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "tier": "silver"
}
```
```json
// 200
{
  "quoteId": "Q-AI414C",
  "currency": "EUR",
  "lines": [
    {
      "pluginId": "base",
      "label": "SUV for 4 days",
      "detail": "€64 a day",
      "amount": 256,
      "kind": "base",
      "runningTotal": 256
    },
    {
      "pluginId": "season",
      "label": "Autumn shoulder season, prices are 10% higher",
      "amount": 25.6,
      "kind": "multiplier",
      "detail": "×1.10",
      "runningTotal": 281.6
    },
    {
      "pluginId": "length",
      "label": "Trips of 3–6 days get 5% off",
      "amount": -14.08,
      "kind": "multiplier",
      "detail": "×0.95",
      "runningTotal": 267.52
    },
    {
      "pluginId": "loyalty",
      "label": "You’re Silver, so you save 5%",
      "amount": -13.38,
      "kind": "multiplier",
      "detail": "×0.95",
      "runningTotal": 254.14
    },
    {
      "pluginId": "young",
      "label": "Young driver fee",
      "detail": "€25 a day · age 22",
      "amount": 100,
      "kind": "fee",
      "runningTotal": 354.14
    },
    {
      "pluginId": "oneway",
      "label": "Dropping off in Munich",
      "detail": "One-way fee",
      "amount": 95,
      "kind": "fee",
      "runningTotal": 449.14
    },
    {
      "pluginId": "addons",
      "label": "GPS navigation",
      "detail": "€9 a day",
      "amount": 36,
      "kind": "addon",
      "runningTotal": 485.14
    },
    {
      "pluginId": "addons",
      "label": "Full cover protection",
      "detail": "€28 a day",
      "amount": 112,
      "kind": "addon",
      "runningTotal": 597.14
    },
    {
      "pluginId": "tax",
      "label": "Taxes and airport fees",
      "detail": "11.5%",
      "amount": 68.67,
      "kind": "tax",
      "runningTotal": 665.81
    }
  ],
  "total": 665.81,
  "dueNow": 0,
  "cardHold": 300,
  "freeCancelUntil": "2026-10-15T10:00"
}
```
<!-- /ex -->

---

## 8. Staff · bookings

### `GET /staff/bookings`

Today's bookings at the branch. Query: `stage` = `reserved` | `on_road` | `returned` | `closed`.

<!-- ex:staff_bookings -->
```http
GET /api/staff/bookings?stage=returned
```
```json
// 200
{
  "date": "2026-10-16",
  "counts": {
    "pickups": 12,
    "on_road": 61,
    "returns_due": 9,
    "to_inspect": 2,
    "closed_week": 148
  },
  "bookings": [
    {
      "ref": "RM-48011",
      "customer": "Luis Ortega",
      "vehicle": "BMW 5 Series · FRA-0203",
      "when": "Returned 08:40 · 10 min early",
      "stage": "returned",
      "addonIds": [],
      "protectionId": "basic",
      "total": 701.33
    },
    {
      "ref": "RM-47994",
      "customer": "Tomasz Nowak",
      "vehicle": "Volkswagen Golf · FRA-0156",
      "when": "Returned 09:55 · on time",
      "stage": "returned",
      "addonIds": [
        "gps"
      ],
      "protectionId": "basic",
      "total": 236.7
    }
  ]
}
```
<!-- /ex -->

### `POST /staff/bookings/{ref}/checkout`

Hands over the keys: `reserved → on_road`. 409 if the booking is in any other stage.

<!-- ex:checkout -->
```http
POST /api/staff/bookings/RM-48190/checkout
```
```json
// 200
{
  "ref": "RM-48190",
  "stage": "on_road"
}
```
<!-- /ex -->

### `POST /staff/bookings/{ref}/inspection`

**No side effects.** It prices a return, and the UI calls it on every change while staff fill the form. `newTotal` = booked total + `chargeNow`.

<!-- ex:inspection -->
```http
POST /api/staff/bookings/RM-48213/inspection
Content-Type: application/json

{
  "returnedAt": "2026-10-20T11:40",
  "fuelEighths": 7,
  "odometer": 12861,
  "zones": [
    {
      "zone": "Front",
      "ok": true
    },
    {
      "zone": "Driver side",
      "ok": true
    },
    {
      "zone": "Rear",
      "ok": true
    },
    {
      "zone": "Passenger side",
      "ok": true
    },
    {
      "zone": "Glass and tires",
      "ok": true
    },
    {
      "zone": "Interior",
      "ok": true
    }
  ]
}
```
```json
// 200
{
  "lines": [
    {
      "label": "Late return",
      "detail": "1 h 40 min late · 29 min grace · 2 h × €16",
      "amount": 32
    },
    {
      "label": "Refuel",
      "detail": "7/8 tank · 7 L × €1.90",
      "amount": 13.3
    },
    {
      "label": "Tax on new charges",
      "detail": "11.5%",
      "amount": 5.21
    }
  ],
  "newTotal": 589.91,
  "chargeNow": 50.51
}
```
<!-- /ex -->

### `POST /staff/bookings/{ref}/close`

Charges `chargeNow`, releases the hold, sets the booking to `closed`. In production this should take the inspection body and recompute, rather than trusting an earlier preview.

<!-- ex:close -->
```http
POST /api/staff/bookings/RM-48213/close
```
```json
// 200
{
  "ref": "RM-48213",
  "status": "closed",
  "trip": {
    "pickup": "FRA",
    "dropoff": "MUC",
    "from": "2026-10-16T10:00",
    "to": "2026-10-20T10:00",
    "driverAge": 35,
    "pickupName": "Frankfurt Airport",
    "dropoffName": "Munich Airport",
    "pickupCity": "Frankfurt",
    "dropoffCity": "Munich"
  },
  "vehicleClass": {
    "id": "suv",
    "name": "SUV",
    "exampleModel": "Toyota RAV4",
    "imageUrl": "/cars/rav4.jpg",
    "seats": 5,
    "bags": 4,
    "transmission": "Automatic",
    "power": "hybrid",
    "efficiency": "Hybrid · 6.0 L/100 km",
    "available": 14,
    "perDay": 60.19,
    "rentalTotal": 240.77,
    "oneWayFee": 0
  },
  "unit": "FRA-0142",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "protectionId": "full",
  "addonIds": [
    "gps"
  ],
  "quote": {
    "quoteId": "Q-BJU7WX",
    "currency": "EUR",
    "lines": [
      {
        "pluginId": "base",
        "label": "SUV for 4 days",
        "detail": "€64 a day",
        "amount": 256,
        "kind": "base",
        "runningTotal": 256
      },
      {
        "pluginId": "season",
        "label": "Autumn shoulder season, prices are 10% higher",
        "amount": 25.6,
        "kind": "multiplier",
        "detail": "×1.10",
        "runningTotal": 281.6
      },
      {
        "pluginId": "length",
        "label": "Trips of 3–6 days get 5% off",
        "amount": -14.08,
        "kind": "multiplier",
        "detail": "×0.95",
        "runningTotal": 267.52
      },
      {
        "pluginId": "loyalty",
        "label": "You’re Gold, so you save 10%",
        "amount": -26.75,
        "kind": "multiplier",
        "detail": "×0.90",
        "runningTotal": 240.77
      },
      {
        "pluginId": "young",
        "label": "Young driver fee",
        "detail": "Skipped · age 35",
        "amount": 0,
        "kind": "skipped",
        "runningTotal": 240.77
      },
      {
        "pluginId": "oneway",
        "label": "Dropping off in Munich",
        "detail": "One-way fee",
        "amount": 95,
        "kind": "fee",
        "runningTotal": 335.77
      },
      {
        "pluginId": "addons",
        "label": "GPS navigation",
        "detail": "€9 a day",
        "amount": 36,
        "kind": "addon",
        "runningTotal": 371.77
      },
      {
        "pluginId": "addons",
        "label": "Full cover protection",
        "detail": "€28 a day",
        "amount": 112,
        "kind": "addon",
        "runningTotal": 483.77
      },
      {
        "pluginId": "tax",
        "label": "Taxes and airport fees",
        "detail": "11.5%",
        "amount": 55.63,
        "kind": "tax",
        "runningTotal": 539.4
      }
    ],
    "total": 539.4,
    "dueNow": 0,
    "cardHold": 300,
    "freeCancelUntil": "2026-10-15T10:00"
  },
  "timeline": [
    {
      "id": "reserved",
      "label": "Reserved",
      "detail": "Confirmed",
      "state": "done"
    },
    {
      "id": "picked_up",
      "label": "Picked up",
      "detail": "Fri 16 Oct, 10:00",
      "state": "done"
    },
    {
      "id": "on_road",
      "label": "On the road",
      "detail": "4 days",
      "state": "done"
    },
    {
      "id": "returned",
      "label": "Returned",
      "detail": "Tue 20 Oct, 10:00 · MUC",
      "state": "done"
    },
    {
      "id": "closed",
      "label": "Closed",
      "detail": "Hold released",
      "state": "done"
    }
  ],
  "policies": [
    {
      "id": "cancel",
      "title": "Free cancellation",
      "body": "Until 24 hours before pick-up. After that we charge one day."
    },
    {
      "id": "fuel",
      "title": "Fuel: full to full",
      "body": "Return it full. Otherwise we refuel at €1.90 per litre."
    },
    "… 3 more"
  ],
  "pickupPoint": "Terminal shuttle, stop 4"
}
```
<!-- /ex -->

---

## 9. Not built yet: what the backend still needs

The UI currently hardcodes a few things the API doesn't provide yet. These are **proposals**: agree on them, add them to `openapi.yaml`, and the frontend will be switched over.

| Proposal | Why | Frontend today |
|---|---|---|
| **Auth.** `POST /auth/login`, `POST /auth/logout`, cookie session; roles `customer`, `staff`, `manager` | Every staff route and `/bookings/{ref}` need protection; unblocking needs `manager` | No sign-in; 401 isn't handled |
| `GET /me` → `{ id, firstName, lastName, tier, cards: [{ brand, last4 }] }` | Loyalty tier and name in the header; the payment check needs a card | Header shows "Gold · Jordan"; tier text is hardcoded on Results and Review |
| `GET /staff/me` → `{ name, initials, role, branches: Location[], branch }` | Branch switcher, staff avatar | "Frankfurt Airport" and "AK" hardcoded; fleet always asks for `FRA` |
| `GET /staff/bookings/{ref}` | The inspection page needs the booked return time and customer | It reads the list and assumes a return at Oct 20 10:00 |
| `POST /bookings/{ref}/license` (multipart) | The "Upload your renewed license" fix | Button does nothing yet |
| **409 `price_changed`** on `POST /bookings` when the re-run quote differs from `quoteId`; include the new `quote` | Prices can change between Review and Reserve | Shown as a plain error |
| Pagination: `limit`, `cursor` on `/staff/fleet` and `/staff/customers`, with `nextCursor` | A real branch has hundreds of cars | All vehicles are returned in one response |
| Server "today" (`date` on staff responses, `Date` header) | Titles like "Bookings · Fri, Oct 16" and "in 12 days" | Uses fixed demo dates |
| Absolute `imageUrl` (CDN) | Images shouldn't depend on the frontend's `/public` | Paths like `/cars/rav4.jpg` |

## 10. Endpoint index

| Method | Path | Purpose |
|---|---|---|
| GET | `/locations` | Branches |
| GET | `/availability` | Classes and prices for a trip |
| GET | `/catalog` | Protections, add-ons, policies |
| POST | `/quotes` | Price one configuration |
| POST | `/eligibility` | Four driver checks |
| POST | `/bookings` | Reserve |
| GET | `/bookings/{ref}` | Booking detail |
| PATCH | `/bookings/{ref}` | Change add-ons, protection, return |
| POST | `/bookings/{ref}/cancel` | Cancel |
| GET | `/staff/fleet` | Fleet board |
| POST | `/staff/fleet` | Add a car |
| GET | `/staff/fleet/{unit}` | Vehicle detail |
| PATCH | `/staff/fleet/{unit}/status` | Move between statuses |
| GET | `/staff/vin/{vin}` | Decode a VIN |
| GET | `/staff/customers` | Customers with checks |
| POST | `/staff/customers/{id}/unblock` | Lift a block |
| GET | `/staff/pricing/plugins` | Pricing pipeline |
| PUT | `/staff/pricing/plugins` | Publish order and on/off |
| GET | `/staff/pricing/plugins/season/bands` | Season bands |
| PUT | `/staff/pricing/plugins/season/bands` | Replace season bands |
| POST | `/staff/pricing/simulate` | Quote for any tier, with skipped lines |
| GET | `/staff/bookings` | Today's bookings |
| POST | `/staff/bookings/{ref}/checkout` | Hand over keys |
| POST | `/staff/bookings/{ref}/inspection` | Price a return (no side effects) |
| POST | `/staff/bookings/{ref}/close` | Charge, release hold, close |
