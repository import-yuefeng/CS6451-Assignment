# Roam · car rental frontend

The web client for the car rental system. It covers the customer booking flow (search → car → extras → driver checks → review → my booking) and the staff console (fleet, bookings, customers, pricing).

The frontend holds **no business rules**. Availability, prices, eligibility and booking state all come from the REST API. The UI only displays what the API returns and puts validation messages next to the right fields.

## Run it

The frontend has no data of its own, so start the backend first:

```bash
cd backend && ./mvnw spring-boot:run     # http://localhost:8080/api
```

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173
```

Vite proxies `/api` to `http://localhost:8080`; set `API_PROXY_TARGET` to point it somewhere else. For a production build, set `VITE_API_BASE_URL` if the API lives on another origin. Sample accounts are listed in [`backend/README.md`](../backend/README.md).

### Demo site

https://car.tomzhu.org (Caddy on the home R4S, files in `/srv/car`) runs against the Spring Boot backend in [`backend/`](../backend/README.md): Caddy proxies `/api` to it. Publish with `npm run deploy`.

## Documentation

- [docs/API.md](../docs/API.md): REST API reference with real request/response examples, domain rules, and what the backend still needs
- [DEVELOPMENT.md](DEVELOPMENT.md): setup, architecture, conventions, adding endpoints, deploying
- [docs/openapi.yaml](../docs/openapi.yaml): machine-readable contract

## For the backend team

- **Backend:** Spring Boot skeleton in [`backend/`](../backend/README.md). Controllers, DTOs, errors and auth are done; business logic goes behind the services, which currently answer with fixed sample data.
- **Contract:** `docs/openapi.yaml`. TypeScript mirror: `src/api/types.ts`.
- **Reference behaviour:** [docs/API.md](../docs/API.md) describes every endpoint, including the pricing plug-in pipeline, the four eligibility checks, late and refuel fees, and 422/409 errors; [docs/api-examples.json](../docs/api-examples.json) has recorded responses. Match them and the UI just works.
- **Money:** always **EUR**, numbers with 2 decimals, and responses say `currency: "EUR"`.
- **Errors:** `{ "error": { "code", "message", "fields": { "<field>": "<message for the customer>" } } }`. Use 422 for validation and 409 for business conflicts.
- **Quote lines** are shown to customers word for word, so write them in plain language (e.g. "You’re Gold, so you save 10%").

## Structure

```
src/
  api/          client (fetch + ApiError), endpoints, react-query hooks, types
  components/   Button, Field, ChoiceCard, Segmented, Chip, Sheet, Timeline, PricePanel, AnimatedMoney…
  pages/customer  Search, Results, Extras, Driver, Review, Booking
  pages/staff     Fleet (drag board), Vehicle, Customers, Pricing, Bookings, Inspection
  lib/motion.ts   spring presets and shared transitions used everywhere
  state/draft.tsx the in-progress booking (sessionStorage)
```

## Motion

Built with [Motion](https://motion.dev). Springs are critically damped by default (`bounce: 0`). The one bounce (`springPop`) is kept for the moment something is confirmed: a tick, a check result landing, a status tag changing.

- Booking steps slide forward or back in the direction you're going.
- Pill groups (stepper, nav, tabs, seat filter) move a shared thumb with `layoutId`. Selectable cards change colour in place and never change size.
- The price breakdown animates each line in and out, and the total counts to the new value.
- Eligibility checks spin and then land one by one. A failure switches the page to "how to fix it".
- Fleet cards can be dragged between status columns. The move is optimistic and rolls back if the server refuses it.
- Pricing plug-ins can be reordered by drag, and the simulator re-runs on every change.
- `MotionConfig reducedMotion="user"` turns slides into fades when the OS asks for reduced motion.

Design source: the "Open Road" boards on the Claude Design canvas.
