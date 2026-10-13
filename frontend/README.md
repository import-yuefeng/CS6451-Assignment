# Roam · car rental frontend

The web client for the car rental system. It covers the customer booking flow (search → car → extras → driver checks → review → my booking) and the staff console (fleet, bookings, customers, pricing).

The frontend holds **no business rules**. Availability, prices, eligibility and booking state all come from the REST API. The UI only displays what the API returns and puts validation messages next to the right fields.

## Run it

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173, served by the mock backend
```

`VITE_USE_MOCKS=true` (in `.env.development`) makes `src/mocks` answer every `/api/*` call, so the whole app works before the backend exists.

### Demo site

https://car.tomzhu.org (Caddy on the home R4S, files in `/srv/car`) runs against the Spring Boot backend in [`backend/`](../backend/README.md): Caddy proxies `/api` to it. Publish with `npm run deploy:live`. `npm run deploy:demo` publishes the mock-only build instead (data lives in each visitor's browser and resets on reload).

### Against the real backend

```bash
VITE_USE_MOCKS=false API_PROXY_TARGET=http://localhost:8080 npm run dev
```

Vite proxies `/api` to `API_PROXY_TARGET`. For a production build, set `VITE_API_BASE_URL` if the API lives on another origin.

## Documentation

- [docs/API.md](../docs/API.md): REST API reference with real request/response examples, domain rules, and what the backend still needs
- [DEVELOPMENT.md](DEVELOPMENT.md): setup, architecture, conventions, adding endpoints, deploying
- [docs/openapi.yaml](../docs/openapi.yaml): machine-readable contract

## For the backend team

- **Backend:** Spring Boot skeleton in [`backend/`](../backend/README.md). Controllers, DTOs, errors and auth are done; business logic goes behind the service interfaces, which currently answer from mocks.
- **Contract:** `docs/openapi.yaml`. TypeScript mirror: `src/api/types.ts`.
- **Reference behaviour:** `src/mocks/handlers.ts` and `src/mocks/pricing.ts` implement every endpoint, including the pricing plug-in pipeline, the four eligibility checks, late and refuel fees, and 422/409 errors. Match their responses and the UI just works.
- **Money:** always **EUR**, numbers with 2 decimals, and responses say `currency: "EUR"`.
- **Errors:** `{ "error": { "code", "message", "fields": { "<field>": "<message for the customer>" } } }`. Use 422 for validation and 409 for business conflicts.
- **Quote lines** are shown to customers word for word, so write them in plain language (e.g. "You’re Gold, so you save 10%").

## Structure

```
src/
  api/          client (fetch + ApiError), endpoints, react-query hooks, types
  mocks/        MSW handlers + seed data + mock pricing engine (dev only)
  components/   Button, Field, Sheet, Timeline, CheckRow, PricePanel, AnimatedMoney…
  pages/customer  Search, Results, Extras, Driver, Review, Booking
  pages/staff     Fleet (drag board), Vehicle, Customers, Pricing, Bookings, Inspection
  lib/motion.ts   spring presets used everywhere
  state/draft.tsx the in-progress booking (sessionStorage)
```

## Motion

Built with [Motion](https://motion.dev). Springs are critically damped by default (`bounce: 0`). Bounce is used only after a gesture that carried momentum (dragging a car, a check result landing).

- Booking steps slide forward or back in the direction you're going.
- Selections (car class, protection, tabs, nav) move a shared highlight with `layoutId`.
- The price breakdown animates each line in and out, and the total counts to the new value.
- Eligibility checks spin and then land one by one. A failure switches the page to "how to fix it".
- Fleet cards can be dragged between status columns. The move is optimistic and rolls back if the server refuses it.
- Pricing plug-ins can be reordered by drag, and the simulator re-runs on every change.
- `MotionConfig reducedMotion="user"` turns slides into fades when the OS asks for reduced motion.

Design source: the "Open Road" boards on the Claude Design canvas.
