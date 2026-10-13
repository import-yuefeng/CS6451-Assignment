# Roam REST API

The contract between the Roam web frontend and the backend. The backend owns every business rule: availability, pricing, driver eligibility, fleet status and the booking lifecycle. The frontend only renders what these endpoints return and shows validation messages next to the fields they name.

- **Machine-readable spec:** [`openapi.yaml`](./openapi.yaml). Import it into Postman, Insomnia or a code generator.
- **Reference implementation:** [`src/mocks/handlers.ts`](../frontend/src/mocks/handlers.ts) and [`src/mocks/pricing.ts`](../frontend/src/mocks/pricing.ts). Every example below is the real output of these mocks.
- **TypeScript types:** [`src/api/types.ts`](../frontend/src/api/types.ts). Keep these, `openapi.yaml` and this file in sync.

> Examples are generated with `npm run docs:examples`, which signs in as the demo accounts, calls each mock endpoint with the mock clock pinned to 2026-10-07 09:30, and rewrites the blocks between `<!-- ex:… -->` markers. Don't edit those blocks by hand.

## Contents

1. [Conventions](#1-conventions)
2. [Authentication and roles](#2-authentication-and-roles)
3. [Errors](#3-errors)
4. [Pagination](#4-pagination)
5. [Domain rules](#5-domain-rules)
6. [Customer endpoints](#6-customer-endpoints)
7. [Staff · fleet](#7-staff--fleet)
8. [Staff · customers](#8-staff--customers)
9. [Staff · pricing](#9-staff--pricing)
10. [Staff · bookings](#10-staff--bookings)
11. [Open questions](#11-open-questions)
12. [Endpoint index](#12-endpoint-index)

---

## 1. Conventions

| Topic | Rule |
|---|---|
| Base URL | `/api`. In development the Vite server proxies `/api` to `http://localhost:8080`. In production, set `VITE_API_BASE_URL` if the API is on another origin. |
| Format | JSON in and out, `Content-Type: application/json`, UTF-8. The one exception is `POST /licenses` (multipart). |
| Money | **EUR**, a JSON number with 2 decimals (`539.4` means €539.40). Never strings, never cents. Every price-bearing response includes `"currency": "EUR"`. |
| Rounding | Round half up to 2 decimals **after every pricing step**, then add. `runningTotal` on each quote line is the rounded total so far. |
| Date-times | Local time at the branch, ISO 8601 without a zone: `2026-10-16T10:00`. Branches are in `Europe/Berlin` / `Europe/Amsterdam`; store UTC internally if you like, but send and accept local. |
| Dates / months | `YYYY-MM-DD` (date of birth, staff `date`), `YYYY-MM` (license expiry), `MM-DD` (season bands). |
| Server clock | Anything that depends on "now" is computed by the server: `Booking.daysUntilPickup`, `StaffBookingsResponse.date`, `StaffBookingDetail.now`, `heldUntil`. The UI never uses the browser clock for these. |
| IDs | Location `code` (`FRA`), class `id` (`suv`), vehicle `unit` (`FRA-0142`, prefixed with its branch), booking `ref` (`RM-48213`), customer `id`. All are strings. |
| Distances | Kilometres. Odometer values are integers in km. |
| Customer-facing text | Strings such as quote `label`, check `detail`, error `message` and `fields` are **shown verbatim**. Write them for customers: plain language, no codes. |
| Images | `imageUrl` may be a path on the frontend (`/cars/rav4.jpg`) or an absolute CDN URL; the UI uses it as-is. Prefer absolute URLs in production. |
| Latency | `POST /quotes` is called on every change on the Extras page, and the return inspection is priced on every change. Keep both under 200 ms. |

## 2. Authentication and roles

Sessions are cookie-based. `POST /auth/login` sets an **HttpOnly, Secure, SameSite=Lax** session cookie; the client sends it on every request (`credentials: 'include'`). If the API is on another origin, enable CORS with credentials for the app's origin.

| Role | Can use |
|---|---|
| (signed out) | `/locations`, `/availability`, `/catalog`, `/quotes` (priced at the Blue tier), `/auth/login` |
| `customer` | Everything above (priced at their own tier), `/me`, `/eligibility`, `/licenses`, `/bookings/**` for **their own** bookings |
| `staff` | `/staff/**` for the branches in `StaffMe.branches`, except the manager-only actions below |
| `manager` | Everything staff can do, plus `PUT /staff/pricing/**` and `POST /staff/customers/{id}/unblock` |

Rules:

- No session → **401** `unauthenticated`. Signed in but wrong role → **403** `forbidden`. A customer asking for someone else's booking gets **404**, so refs can't be probed.
- Prices depend on the signed-in customer's loyalty tier. After sign-in or sign-out the UI refetches everything.
- Staff choose a branch in the header. Every staff call that is branch-scoped sends it as `?location=` (or `location` in the body); the server checks it against the staff member's branches and answers **403** otherwise.

The client treats a 401 on any call as "signed out": the customer site opens a sign-in sheet, and the staff console redirects to `/staff/login?next=…`.

### `POST /auth/login`

Body: `{ email, password }`. Returns the role so the UI can check it signed in on the right surface (a customer account can't use the staff console and the other way round).

<!-- ex:login -->
```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "jordan@roam.test",
  "password": "roam-demo"
}
```
```json
// 200
{
  "role": "customer"
}
```
<!-- /ex -->

<!-- ex:login_401 -->
```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "jordan@roam.test",
  "password": "wrong"
}
```
```json
// 401
{
  "error": {
    "code": "invalid_credentials",
    "message": "That email and password don’t match."
  }
}
```
<!-- /ex -->

### `POST /auth/logout`

Clears the session. **204**, no body.

### `GET /me`

The signed-in customer. `driver` is the saved driver profile; the driver step is prefilled from it. `cards` drives the payment check. 401 when signed out, 403 for staff accounts.

<!-- ex:me -->
```http
GET /api/me
```
```json
// 200
{
  "id": "c1",
  "firstName": "Jordan",
  "lastName": "Reyes",
  "email": "jordan@roam.test",
  "tier": "gold",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "1991-04-12",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "cards": [
    {
      "brand": "Visa",
      "last4": "4417"
    }
  ]
}
```
<!-- /ex -->

<!-- ex:me_401 -->
```http
GET /api/me
```
```json
// 401
{
  "error": {
    "code": "unauthenticated",
    "message": "Please sign in to continue."
  }
}
```
<!-- /ex -->

### `GET /staff/me`

The signed-in staff member, their role, and the branches they may work in. `defaultBranch` is preselected the first time.

<!-- ex:staff_me -->
```http
GET /api/staff/me
```
```json
// 200
{
  "id": "s1",
  "name": "Ana Kovač",
  "initials": "AK",
  "role": "staff",
  "branches": [
    {
      "code": "FRA",
      "name": "Frankfurt Airport",
      "city": "Frankfurt"
    },
    {
      "code": "MUC",
      "name": "Munich Airport",
      "city": "Munich"
    }
  ],
  "defaultBranch": "FRA"
}
```
<!-- /ex -->

<!-- ex:staff_me_401 -->
```http
GET /api/staff/me
```
```json
// 401
{
  "error": {
    "code": "unauthenticated",
    "message": "Please sign in to continue."
  }
}
```
<!-- /ex -->

## 3. Errors

Every non-2xx response has this body:

```json
{ "error": { "code": "validation_failed", "message": "Some trip details need a look.", "fields": { "to": "Return has to be after pick-up." } } }
```

| Status | `code` | When | What the UI does |
|---|---|---|---|
| 400 | `bad_request` | Body isn't valid JSON or misses required keys | Shows `message` in a toast |
| 401 | `unauthenticated`, `invalid_credentials` | No session / wrong email or password | Opens sign-in (customer) or redirects to `/staff/login` (staff); on the login form shows `message` |
| 403 | `forbidden` | Signed in, wrong role or branch | Shows `message`; manager-only buttons are disabled up front |
| 404 | `not_found` | Unknown `ref`, `unit` or `id`, or a booking that isn't yours | Shows a not-found state |
| 409 | `conflict` | A business rule blocks the action (car still on rent, wrong booking stage) | Shows `message`, rolls back optimistic UI |
| 409 | `not_eligible` | `POST /bookings` but the driver fails a check | Shows `message` |
| 409 | `price_changed` | `POST /bookings` but the server's price differs from `quoteId` | Shows old vs new price and asks to confirm. **Carries `error.quote`**, the new quote |
| 422 | `validation_failed` | One or more fields are invalid | Puts each `fields[key]` message under the matching input |
| 5xx | any | Server fault | Generic toast; reads are retried once |
| – | `network` | The request never reached the server (client-side only) | "We can’t reach the server" |

**The keys in `fields` must match request field names** (`pickup`, `to`, `dateOfBirth`, `licenseExpiry`, `file`, `plate`, `reason`, `note`, `acceptedTerms`…). For season bands they're band ids, and for pipeline order the key is `order`.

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

## 4. Pagination

List endpoints that can grow (`GET /staff/fleet`, `GET /staff/customers`) are cursor-paginated:

| Query | Meaning |
|---|---|
| `limit` | Page size, 1–200. Defaults: fleet 50, customers 25 |
| `cursor` | Opaque string from the previous page's `nextCursor`. Omit for the first page |

Responses add `nextCursor` (`null` on the last page) and `total` (items matching the filters across all pages). Treat the cursor as opaque: the mock uses an offset, a real backend may encode a keyset.

The fleet board loads each status column separately: 4 cars first, then 8 more per "Show more".

<!-- ex:fleet_page2 -->
```http
GET /api/staff/fleet?location=FRA&status=available&limit=4&cursor=4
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
      "unit": "FRA-0301",
      "model": "Tesla Model 3",
      "year": 2024,
      "classId": "midsize",
      "className": "Midsize",
      "plate": "F-PB 401",
      "status": "available",
      "note": "Lot B · Bay 2",
      "odometer": 19077,
      "imageUrl": "/cars/model3.jpg",
      "electric": true
    },
    {
      "unit": "FRA-0302",
      "model": "Toyota RAV4",
      "year": 2025,
      "classId": "suv",
      "className": "SUV",
      "plate": "F-QI 402",
      "status": "available",
      "note": "Lot C · Bay 3",
      "odometer": 20054,
      "imageUrl": "/cars/rav4.jpg",
      "electric": false
    },
    "… 2 more"
  ],
  "nextCursor": "8",
  "total": 38
}
```
<!-- /ex -->

## 5. Domain rules

These rules live in the backend. The mocks implement them so the UI can be built; treat the numbers as defaults that staff can change.

### 5.1 Rental length

`days = ceil((to − from) / 24 h)`, minimum 1. Oct 16 10:00 → Oct 20 10:00 is 4 days.

### 5.2 Pricing pipeline

A quote is produced by running the **enabled plug-ins in their configured order** (managers can reorder and toggle them, see §9). Each plug-in appends one or more `QuoteLine`s:

| Order | Plug-in `id` | Kind | Effect | Default values |
|---|---|---|---|---|
| 1 | `base` | base | `class base rate × days` | Compact 42, Midsize 58, SUV 64, Premium 96, Minivan 78, Convertible 88 €/day |
| 2 | `season` | multiplier | × multiplier of the band containing the pick-up date | Winter 0.90 (Jan 6–Mar 14), Spring break 1.15 (Mar 15–Apr 12), Summer 1.25 (Jun 1–Aug 31), Autumn shoulder 1.10 (Sep 1–Nov 20), Holidays 1.30 (Nov 21–Jan 5), otherwise 1.00 |
| 3 | `length` | multiplier | Discount by rental length | 3–6 days × 0.95, 7+ days × 0.85 |
| 4 | `loyalty` | multiplier | The **signed-in customer's** tier | Blue 1.00 (also signed out), Silver 0.95, Gold 0.90 |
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

### 5.3 Quotes and price changes

Every `/quotes` response has a `quoteId`. The server keeps what it quoted. On `POST /bookings` it **re-prices from scratch**, using the age computed from `driver.dateOfBirth` (not the `trip.driverAge` chosen on the search page) and the signed-in customer's tier. If the total differs from the quote, or the quote is unknown or expired, it answers **409 `price_changed`** with the new quote in `error.quote`. The UI shows old and new price; when the customer confirms, it sends `POST /bookings` again with the new `quoteId`.

### 5.4 Driver eligibility

`POST /eligibility` runs four checks. Each returns `pass`, `warn` or `fail`. The driver is eligible when **no check fails**; warnings are allowed.

| Check `id` | pass | warn | fail |
|---|---|---|---|
| `age` | 25 or older at pick-up | 21–24 (young-driver fee applies) | under 21 |
| `license` | Expiry month after the return month | Expires during the trip | Expiry month before the pick-up month |
| `history` | No blacklist entry | – | On the blacklist (unpaid damage, fraud…) |
| `payment` | A card on file can take the €300 hold | – | No card, or the hold is declined |

When `eligible` is `false`, also return `heldUntil` (the car is kept until then: 24 h before pick-up in the mock), a customer-facing `headline` and `explanation`, and `fixes`: the options the UI turns into buttons (`upload_license`, `change_driver`, `call`).

`upload_license` opens a file picker and posts to `POST /licenses`. On success the UI updates the driver with the returned license data and runs `/eligibility` again.

### 5.5 Booking lifecycle (customer view)

```
reserved ──checkout──▶ picked_up ──(on the road)──▶ returned ──close──▶ closed
    │
    └──cancel──▶ cancelled        (free until 24 h before pick-up)
```

`Booking.timeline` is the server's rendering of this for the customer: 5 steps (`reserved`, `picked_up`, `on_road`, `returned`, `closed`), each `done` / `current` / `todo`. Only `reserved` bookings can be changed or cancelled (409 otherwise).

### 5.6 Vehicle status (fleet board)

`available`, `reserved`, `on_rent`, `maintenance`, `retired`. Staff move cars by dragging between columns, which calls `PATCH /staff/fleet/{unit}/status`. Rules:

- `on_rent → available` is **409**: a car comes back through the booking check-in, not the board.
- `→ maintenance` requires a `reason` (422 without it) and opens a repair ticket. Open bookings for that car should be moved to another unit.
- `retired` is terminal (409 on any change).

### 5.7 Return charges

At return inspection (`POST /staff/bookings/{ref}/inspection`):

| Charge | Rule |
|---|---|
| Late return | Counted from the **booked** return time (`StaffBookingDetail.to`): 29 minutes of grace, then €16 per started hour |
| Refuel | Missing eighths × 7 L × €1.90 (a 56 L tank) |
| Damage | Listed per zone; the amount depends on the protection tier (€0 under Full cover) |
| Tax | Pick-up branch rate on the new charges |

The card hold (€300) is released when the booking is closed.

---

## 6. Customer endpoints

### `GET /locations`

The branches available for pick-up and return. Public.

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

Vehicle classes for a trip, with prices after season, length and loyalty. Public; signed-in customers see their tier's price.

| Query | Type | Required | Notes |
|---|---|---|---|
| `pickup` | string | ✓ | Location code |
| `dropoff` | string | ✓ | Location code; same as `pickup` for a round trip |
| `from`, `to` | local date-time | ✓ | `to` must be after `from` |
| `driverAge` | integer | ✓ | ≥ 21. Used for this price only; the booking re-checks the real age (§5.3) |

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

Protection tiers, add-ons and the policy texts shown on the review page. Public.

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

Prices one configuration. Public. Called on every change on the Extras page and again on Review. Returns the lines in pipeline order; the UI shows them word for word.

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
  "quoteId": "Q-RKJ1MA",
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

### `POST /eligibility` · customer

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

### `POST /licenses` · customer

Uploads a renewed license. `multipart/form-data` with `file` (JPG, PNG, HEIC, WebP or PDF, at most 10 MB) and `licenseNumber`. Returns `verified` with the new license data, or `pending_review` when a person has to look at it (the UI then tells the customer and lets them continue later).

<!-- ex:license_upload -->
```http
POST /api/licenses
Content-Type: multipart/form-data

file: <image/jpeg, 2048 bytes>
licenseNumber: B072RX49104
```
```json
// 200
{
  "status": "verified",
  "licenseNumber": "B072RX49104",
  "licenseRegion": "Germany",
  "licenseExpiry": "2036-10"
}
```
<!-- /ex -->

<!-- ex:license_upload_422 -->
```http
POST /api/licenses
Content-Type: multipart/form-data

file: <text/plain, 5 bytes>
```
```json
// 422
{
  "error": {
    "code": "validation_failed",
    "message": "That file type isn’t supported.",
    "fields": {
      "file": "Use a JPG, PNG, HEIC or PDF."
    }
  }
}
```
<!-- /ex -->

### `POST /bookings` · customer

Reserves the car. The server must **re-run pricing and eligibility** (§5.3). Never trust the client's numbers.

| Body | Notes |
|---|---|
| `trip`, `classId`, `protectionId`, `addonIds` | As in `/quotes` |
| `quoteId` | From the last `/quotes` response, or from `error.quote` after a `price_changed` |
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
  "quoteId": "Q-RKJ1MA",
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
    "quoteId": "Q-O68SYG",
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
  "pickupPoint": "Terminal shuttle, stop 4",
  "daysUntilPickup": 10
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
  "quoteId": "Q-RKJ1MA",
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
  "quoteId": "Q-RKJ1MA",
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

Price changed. Here the quote assumed age 35, but the license says the driver is 22, so the young-driver fee applies:

<!-- ex:booking_price_changed -->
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
  "quoteId": "Q-RKJ1MA",
  "driver": {
    "firstName": "Jordan",
    "lastName": "Reyes",
    "dateOfBirth": "2004-05-01",
    "phone": "+49 69 5550 1480",
    "licenseNumber": "B072RX49104",
    "licenseRegion": "Germany",
    "licenseExpiry": "2029-03"
  },
  "acceptedTerms": true
}
```
```json
// 409
{
  "error": {
    "code": "price_changed",
    "message": "The price changed from €539.40 to €650.90.",
    "quote": {
      "quoteId": "Q-DDMW0B",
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
          "detail": "€25 a day · age 22",
          "amount": 100,
          "kind": "fee",
          "runningTotal": 340.77
        },
        {
          "pluginId": "oneway",
          "label": "Dropping off in Munich",
          "detail": "One-way fee",
          "amount": 95,
          "kind": "fee",
          "runningTotal": 435.77
        },
        {
          "pluginId": "addons",
          "label": "GPS navigation",
          "detail": "€9 a day",
          "amount": 36,
          "kind": "addon",
          "runningTotal": 471.77
        },
        {
          "pluginId": "addons",
          "label": "Full cover protection",
          "detail": "€28 a day",
          "amount": 112,
          "kind": "addon",
          "runningTotal": 583.77
        },
        {
          "pluginId": "tax",
          "label": "Taxes and airport fees",
          "detail": "11.5%",
          "amount": 67.13,
          "kind": "tax",
          "runningTotal": 650.9
        }
      ],
      "total": 650.9,
      "dueNow": 0,
      "cardHold": 300,
      "freeCancelUntil": "2026-10-15T10:00"
    }
  }
}
```
<!-- /ex -->

### `GET /bookings/{ref}` · customer, own bookings

`daysUntilPickup` comes from the server's clock (0 means today).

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
    "perDay": 66.88,
    "rentalTotal": 267.52,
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
    "quoteId": "Q-CJ41VA",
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
  "pickupPoint": "Terminal shuttle, stop 4",
  "daysUntilPickup": 10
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

### `PATCH /bookings/{ref}` · customer, own bookings

Changes add-ons, protection or the return time before pick-up. Send only the fields that change. The response is the whole booking with a recalculated `quote`. 409 once the booking isn't `reserved`.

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
    "quoteId": "Q-4I4EM1",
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
  "pickupPoint": "Terminal shuttle, stop 4",
  "daysUntilPickup": 10
}
```
<!-- /ex -->

### `POST /bookings/{ref}/cancel` · customer, own bookings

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
    "quoteId": "Q-4I4EM1",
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
  "pickupPoint": "Terminal shuttle, stop 4",
  "daysUntilPickup": 10
}
```
<!-- /ex -->

---

## 7. Staff · fleet

All staff endpoints need a `staff` or `manager` session.

### `GET /staff/fleet`

| Query | Notes |
|---|---|
| `location` | ✓ Branch code; must be one of your branches (403 otherwise) |
| `status` | Optional filter; the board asks once per column |
| `classId` | Optional filter |
| `search` | Matches unit, plate or model, case-insensitive |
| `limit`, `cursor` | See §4 |

`counts` always covers the whole branch, ignoring filters, so the column headers stay correct while searching.

<!-- ex:fleet -->
```http
GET /api/staff/fleet?location=FRA&status=available&limit=4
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
      "unit": "FRA-0203",
      "model": "BMW 5 Series",
      "year": 2025,
      "classId": "premium",
      "className": "Premium",
      "plate": "F-MB 87",
      "status": "available",
      "note": "Lot A · Bay 3",
      "odometer": 6215,
      "imageUrl": "/cars/bmw5.jpg",
      "electric": false
    },
    "… 2 more"
  ],
  "nextCursor": "4",
  "total": 38
}
```
<!-- /ex -->

<!-- ex:fleet_403 -->
```http
GET /api/staff/fleet?location=BER
```
```json
// 403
{
  "error": {
    "code": "forbidden",
    "message": "You don’t have access to BER."
  }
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

Adds a car to `location` (one of your branches). `availableImmediately: false` puts it in maintenance with an intake inspection. Plates must be unique (422 `fields.plate`).

<!-- ex:vehicle_create -->
```http
POST /api/staff/fleet
Content-Type: application/json

{
  "location": "FRA",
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
  "unit": "FRA-0525",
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

## 8. Staff · customers

### `GET /staff/customers`

Query: `search` (matches the name), `limit`, `cursor` (§4). Each customer has the four check results and an overall `result`: `eligible`, `review` or `blocked`.

<!-- ex:customers -->
```http
GET /api/staff/customers?limit=3
```
```json
// 200
{
  "customers": [
    {
      "id": "c1",
      "name": "Jordan Reyes",
      "tier": "gold",
      "since": "2023",
      "rentals": 7,
      "checks": {
        "license": {
          "status": "pass",
          "label": "DE · to 2029"
        },
        "age": {
          "status": "pass",
          "label": "35"
        },
        "history": {
          "status": "pass",
          "label": "Clear"
        },
        "payment": {
          "status": "pass",
          "label": "Visa 4417"
        }
      },
      "result": "eligible",
      "audit": []
    },
    {
      "id": "c2",
      "name": "Priya Natarajan",
      "tier": "silver",
      "since": "2023",
      "rentals": 8,
      "checks": {
        "license": {
          "status": "pass",
          "label": "NL · to 2028"
        },
        "age": {
          "status": "pass",
          "label": "41"
        },
        "history": {
          "status": "pass",
          "label": "Clear"
        },
        "payment": {
          "status": "pass",
          "label": "Amex 1009"
        }
      },
      "result": "eligible",
      "audit": []
    },
    {
      "id": "c3",
      "name": "Marcus Webb",
      "tier": "blue",
      "since": "2023",
      "rentals": 9,
      "checks": {
        "license": {
          "status": "pass",
          "label": "FR · to 2030"
        },
        "age": {
          "status": "warn",
          "label": "23 · +€25/day"
        },
        "history": {
          "status": "pass",
          "label": "Clear"
        },
        "payment": {
          "status": "pass",
          "label": "Visa 8812"
        }
      },
      "result": "eligible",
      "audit": []
    }
  ],
  "nextCursor": "3",
  "total": 7
}
```
<!-- /ex -->

### `POST /staff/customers/{id}/unblock` · manager

Body: `{ note }`, at least 10 characters. Moves the customer to `review` and appends to `audit` with the manager's name.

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
      "by": "Lena B.",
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

A staff (non-manager) account:

<!-- ex:unblock_403 -->
```http
POST /api/staff/customers/c4/unblock
Content-Type: application/json

{
  "note": "Damage paid in full on Oct 5, receipt R-118."
}
```
```json
// 403
{
  "error": {
    "code": "forbidden",
    "message": "Only a manager can do this."
  }
}
```
<!-- /ex -->

---

## 9. Staff · pricing

The pipeline and season bands apply to all branches. Staff can read them and use the simulator; only managers can publish.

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

### `PUT /staff/pricing/plugins` · manager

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

### `GET /staff/pricing/plugins/season/bands` · `PUT` manager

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

Same body as `/quotes` plus `tier`. Unlike the customer view, the staff simulator shows `skipped` lines. The UI prices from the selected branch.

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
  "quoteId": "Q-RWYFQY",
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

## 10. Staff · bookings

### `GET /staff/bookings`

Bookings at a branch (picked up or dropped off there). Query: `location` (✓), `stage` = `reserved` | `on_road` | `returned` | `closed`. `date` is the server's today at that branch and titles the page.

<!-- ex:staff_bookings -->
```http
GET /api/staff/bookings?location=FRA&stage=returned
```
```json
// 200
{
  "location": {
    "code": "FRA",
    "name": "Frankfurt Airport",
    "city": "Frankfurt"
  },
  "date": "2026-10-07",
  "counts": {
    "pickups": 2,
    "on_road": 2,
    "returns_due": 1,
    "to_inspect": 2,
    "closed_week": 1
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

### `GET /staff/bookings/{ref}`

Everything the return inspection needs: the booked return time `to` (late fees count from it), `returnedAt` once the car is back, the `unit`, and the server's `now` (used as the default return time when checking a car in).

<!-- ex:staff_booking -->
```http
GET /api/staff/bookings/RM-48011
```
```json
// 200
{
  "ref": "RM-48011",
  "customer": "Luis Ortega",
  "vehicle": "BMW 5 Series · FRA-0203",
  "unit": "FRA-0203",
  "when": "Returned 08:40 · 10 min early",
  "stage": "returned",
  "addonIds": [],
  "protectionId": "basic",
  "total": 701.33,
  "pickup": "FRA",
  "dropoff": "FRA",
  "from": "2026-10-02T08:50",
  "to": "2026-10-07T08:50",
  "returnedAt": "2026-10-07T08:40",
  "now": "2026-10-07T09:30"
}
```
<!-- /ex -->

### `POST /staff/bookings/{ref}/checkout`

Hands over the keys: `reserved → on_road` (the customer sees `picked_up`). 409 if the booking is in any other stage.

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

| Body | Notes |
|---|---|
| `returnedAt` | Local date-time the car came back |
| `fuelEighths` | 0–8 |
| `odometer` | km |
| `zones` | `[{ zone, ok }]` for Front, Driver side, Rear, Passenger side, Glass and tires, Interior |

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

Takes **the same body as `/inspection`**, prices it again on the server, charges `chargeNow`, releases the hold and sets the booking to `closed`. 409 if it's already closed.

<!-- ex:close -->
```http
POST /api/staff/bookings/RM-48213/close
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
    "perDay": 66.88,
    "rentalTotal": 267.52,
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
    "quoteId": "Q-CJ41VA",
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
  "pickupPoint": "Terminal shuttle, stop 4",
  "daysUntilPickup": 10
}
```
<!-- /ex -->

---

## 11. Open questions

Decisions the backend team still has to make. The frontend works either way, but the contract above assumes the first option.

| Question | Assumed here | Alternative |
|---|---|---|
| Session mechanism | HttpOnly cookie + CORS with credentials | Bearer token in `Authorization`; the client would need to store and send it |
| Who verifies uploaded licenses | Automatic check returns `verified` at once | Always `pending_review`, then a staff queue |
| Quote lifetime | A `quoteId` stays valid until the price changes | Fixed expiry (e.g. 30 min) → `price_changed` with "Your quote has expired" |
| Payment | A card on file is enough for the €300 hold check | A real authorisation at reserve time, with 3-D Secure in the UI |
| Customer sign-up and password reset | Not in the UI yet | Add `/auth/register`, `/auth/reset` when needed |
| Bookings list for customers | Only by ref (`/bookings/{ref}`) | `GET /me/bookings` for a "My trips" page |

## 12. Endpoint index

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/auth/login` | anyone | Sign in, sets the session cookie |
| POST | `/auth/logout` | anyone | Sign out |
| GET | `/me` | customer | Current customer, driver profile, cards |
| GET | `/staff/me` | staff | Current staff member, role, branches |
| GET | `/locations` | anyone | Branches |
| GET | `/availability` | anyone | Classes and prices for a trip |
| GET | `/catalog` | anyone | Protections, add-ons, policies |
| POST | `/quotes` | anyone | Price one configuration |
| POST | `/eligibility` | customer | Four driver checks |
| POST | `/licenses` | customer | Upload a renewed license |
| POST | `/bookings` | customer | Reserve |
| GET | `/bookings/{ref}` | customer (own) | Booking detail |
| PATCH | `/bookings/{ref}` | customer (own) | Change add-ons, protection, return |
| POST | `/bookings/{ref}/cancel` | customer (own) | Cancel |
| GET | `/staff/fleet` | staff | Fleet board, paginated |
| POST | `/staff/fleet` | staff | Add a car |
| GET | `/staff/fleet/{unit}` | staff | Vehicle detail |
| PATCH | `/staff/fleet/{unit}/status` | staff | Move between statuses |
| GET | `/staff/vin/{vin}` | staff | Decode a VIN |
| GET | `/staff/customers` | staff | Customers with checks, paginated |
| POST | `/staff/customers/{id}/unblock` | manager | Lift a block |
| GET | `/staff/pricing/plugins` | staff | Pricing pipeline |
| PUT | `/staff/pricing/plugins` | manager | Publish order and on/off |
| GET | `/staff/pricing/plugins/season/bands` | staff | Season bands |
| PUT | `/staff/pricing/plugins/season/bands` | manager | Replace season bands |
| POST | `/staff/pricing/simulate` | staff | Quote for any tier, with skipped lines |
| GET | `/staff/bookings` | staff | Bookings at a branch |
| GET | `/staff/bookings/{ref}` | staff | One booking, with due time and server clock |
| POST | `/staff/bookings/{ref}/checkout` | staff | Hand over keys |
| POST | `/staff/bookings/{ref}/inspection` | staff | Price a return (no side effects) |
| POST | `/staff/bookings/{ref}/close` | staff | Re-price, charge, release hold, close |
