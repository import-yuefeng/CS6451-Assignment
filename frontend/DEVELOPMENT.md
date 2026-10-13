# Development guide

Roam is the web frontend of the car rental system. It's a React single-page app that talks to the backend only through the REST API in [docs/API.md](../docs/API.md). It holds no business rules: prices, eligibility, availability and booking state always come from the server.

## Quick start

```bash
cd frontend
npm install
npm run dev            # http://localhost:5173 with the mock backend
```

Customer flow starts at `/`, the staff console at `/staff` (sign-in at `/staff/login`).

### Demo accounts (mock backend only)

All use the password **`roam-demo`**. The sign-in forms list them as one-click buttons while `VITE_USE_MOCKS=true`.

| Email | Role | What it shows |
|---|---|---|
| `jordan@roam.test` | customer, Gold | Happy path; owns booking `RM-48213` |
| `priya@roam.test` | customer, Silver | License expired → not eligible → upload a renewed license |
| `ana@roam.test` | staff | Branches FRA and MUC; manager-only actions are disabled |
| `lena@roam.test` | manager | All four branches; can publish pricing and lift blocks |

Requirements: Node 22+ (developed on Node 25), npm 11.

## Scripts

| Command | What it does |
|---|---|
| `npm run dev` | Vite dev server with hot reload |
| `npm run build` | Type-check (`tsc -b`) and build to `dist/` |
| `npm run preview` | Serve the built `dist/` |
| `npm run lint` | oxlint |
| `npm run docs:examples` | Call every mock endpoint, write `docs/api-examples.json`, and refresh the examples in `docs/API.md` |
| `npm run deploy:live` | Build against the real backend and publish to https://car.tomzhu.org (see [Deploying](#deploying)) |
| `npm run deploy:demo` | Same, but with the mock backend baked in |

## Configuration

Vite reads `.env.development` for `dev` and `.env.production` for `build`.

| Variable | Where | Meaning |
|---|---|---|
| `VITE_USE_MOCKS` | build-time | `true`: `/api/*` is answered in the browser by `src/mocks`. `false`: real HTTP requests |
| `VITE_API_BASE_URL` | build-time | Origin of the API when it isn't the same origin as the app, e.g. `https://api.example.com`. Empty means same origin (`/api`) |
| `API_PROXY_TARGET` | dev server | Where Vite proxies `/api` in dev when mocks are off. Default `http://localhost:8080` |

### Working against the real backend

```bash
VITE_USE_MOCKS=false API_PROXY_TARGET=http://localhost:8080 npm run dev
```

The proxy keeps the browser on one origin, so you don't need CORS in development. In production either serve the API under the same origin at `/api`, or set `VITE_API_BASE_URL` and have the backend allow CORS **with credentials** for the app's origin (the client sends cookies).

## Project layout

```
src/
  main.tsx              boot; starts the mock worker when VITE_USE_MOCKS=true
  App.tsx               providers (React Query, Motion, toasts, draft) + routes
  layouts.tsx           customer header + stepper, staff header + nav, page transitions
  api/
    types.ts            request/response types — mirror of docs/openapi.yaml
    client.ts           fetch wrapper; throws ApiError { status, code, fields }
    endpoints.ts        one function per REST endpoint
    hooks.ts            React Query hooks and query keys
  mocks/                dev-only backend (MSW)
    data.ts             seed data: branches, classes, fleet, customers, pricing config
    pricing.ts          mock pricing pipeline
    handlers.ts         every endpoint, incl. auth (401/403), validation (422), conflicts (409)
    session.ts          mock sign-in session (sessionStorage)
    clock.ts            mock server clock; pinned by the docs script
    browser.ts          MSW worker setup
  state/draft.tsx       the customer's in-progress booking (sessionStorage)
  state/session.tsx     current user (GET /me, /staff/me), sign-in/out, 401 handling, sign-in prompt
  state/branch.tsx      the staff member's selected branch (localStorage)
  components/
    ui.tsx              Button, Field, Tag, Sheet, Timeline, CheckRow, AnimatedMoney, PriceLines…
    PricePanel.tsx      the sticky "What you'll pay" panel
    SignIn.tsx          sign-in form, customer sign-in sheet, demo account buttons
    toast.tsx           toast provider
  pages/customer/       Search → Results → Extras → Driver → Review → Booking
  pages/staff/          Fleet, Vehicle, Customers, Pricing, Bookings, Inspection
  lib/format.ts         EUR and date formatting (Intl, en-IE / en-GB)
  lib/motion.ts         spring presets and shared variants
  index.css             design tokens (light + dark) and base styles
public/cars/            vehicle photos (Unsplash licence)
scripts/                api-examples.ts, deploy.sh
../docs/                API.md, openapi.yaml, api-examples.json (the contract, shared with backend/)
../backend/             Spring Boot API (see backend/README.md)
```

## Routes

| Path | Page | Main API calls |
|---|---|---|
| `/` | Search | `GET /locations`, `GET /availability` (to validate before navigating) |
| `/cars` | Results | `GET /availability` |
| `/book/extras` | Extras + live price | `GET /catalog`, `POST /quotes` on every change |
| `/book/driver` | Driver checks (needs sign-in) | `GET /me` to prefill, `POST /eligibility`, `POST /licenses` |
| `/book/review` | Review + reserve | `POST /quotes`, `POST /bookings` (handles `price_changed`) |
| `/bookings/:ref` | My booking | `GET /bookings/{ref}`, `PATCH`, `POST …/cancel` |
| `/staff/login` | Staff sign-in | `POST /auth/login`, then `GET /staff/me` |
| `/staff/fleet` | Fleet board | `GET /staff/fleet` (one paginated query per column), `PATCH …/status`, `GET /staff/vin/{vin}`, `POST /staff/fleet` |
| `/staff/fleet/:unit` | Vehicle | `GET /staff/fleet/{unit}`, `PATCH …/status` |
| `/staff/customers` | Customers | `GET /staff/customers`, `POST …/unblock` |
| `/staff/pricing` | Pricing | plug-ins, season bands, `POST /staff/pricing/simulate` |
| `/staff/bookings` | Bookings | `GET /staff/bookings`, `POST …/checkout` |
| `/staff/bookings/:ref/inspect` | Return inspection | `GET /staff/bookings/{ref}`, `POST …/inspection` (live), `POST …/close` |

## How data flows

```
page ──▶ hooks.ts (React Query) ──▶ endpoints.ts ──▶ client.ts ──fetch──▶ /api/*
                                                                     │
                                         VITE_USE_MOCKS=true ──▶ src/mocks (in the browser)
                                         VITE_USE_MOCKS=false ─▶ backend
```

- **Reads** go through React Query (`useQuery`). Query keys live in `qk` in `hooks.ts`. Quotes use `placeholderData: keepPreviousData`, so the price panel animates from the old numbers to the new ones instead of flashing empty.
- **Writes** use `useMutation`. On success, patch the cache with the server's response (`setQueryData`) or invalidate the key. The fleet board updates optimistically and rolls back in `onError`.
- **Errors:** `client.ts` turns any non-2xx response into `ApiError`. Pages read `err.fields` for 422 and put each message on its field (`<Field error={…}>`); other errors become a toast or a `<Notice>`.
- **Booking draft:** trip, class, protection, add-ons and driver are kept in `state/draft.tsx` (sessionStorage key `roam.draft.v3`) so a refresh mid-flow doesn't lose anything. Bump the key when the draft shape changes.
- **Session:** `useMe()` / `useStaffMe()` return the user, `null` when signed out (401/403), or `undefined` while loading. Any 401 from any call fires `roam:unauthenticated`; `SessionProvider` then sets both to `null`.
  - Customer side: browsing and pricing work signed out. The driver step and Reserve call `useSignInPrompt().request(reason)`, which opens the sign-in sheet and resolves `true` once signed in, so the flow continues where it was.
  - Staff side: `StaffLayout` redirects to `/staff/login?next=…` when `useStaffMe()` is `null`, and wraps the console in `BranchProvider`. Branch-scoped calls read `useBranch().branch.code`.
  - Signing in or out invalidates every query, because prices depend on the customer's loyalty tier.
- **Roles in the UI:** manager-only actions (publish pricing, lift a block) are disabled with a tooltip for `staff`. The server still enforces it (403).
- **Retries:** reads retry once on network/5xx errors only; 4xx answers are final.

## Changing or adding an endpoint

Do every step, in this order, so the frontend, mocks and docs never drift:

1. **Contract:** edit `docs/openapi.yaml`.
2. **Types:** mirror it in `src/api/types.ts`.
3. **Client:** add or adjust the function in `src/api/endpoints.ts` (and a hook in `hooks.ts` if it's a read).
4. **Mock:** implement it in `src/mocks/handlers.ts`, including its 422/409 cases.
5. **Docs:** add a section and an `<!-- ex:name --><!-- /ex -->` marker to `docs/API.md`, add a `call('name', …)` line to `scripts/api-examples.ts`, then run `npm run docs:examples`.
6. **Check:** run `npm run build`, then click through the affected page with mocks on.

## Design system

Tokens are CSS variables in `src/index.css`, with a dark theme under `prefers-color-scheme: dark`. Use the variables, never raw hex, so both themes keep working.

| Token | Use |
|---|---|
| `--bg`, `--surface`, `--sand`, `--line` | Page ground, cards, insets, borders |
| `--ink`, `--ink-2`, `--ink-3` | Text, secondary text, captions (all ≥ 4.5:1 on their grounds) |
| `--accent`, `--accent-bg`, `--on-accent` | Forest green: primary actions, selection, savings |
| `--gold`, `--danger`, `--blue` (+ `-bg`) | Loyalty, errors/damage, reserved |
| `--r-field` 12, `--r-tile` 14, `--r-card` 20, `--r-panel` 28 | Radii |
| `--display` (Bricolage Grotesque), `--body` (Figtree) | Type; fonts are bundled through @fontsource, no Google Fonts call |

Status is never shown by colour alone: tags always carry a word. Controls are real `<button>`, `<input>` and `<label>` elements, and icon-only buttons have an `aria-label`.

The design source is the "Open Road" canvas on Claude Design (Customer, Staff and Design system pages).

## Motion

Built with [Motion](https://motion.dev) (`motion/react`). Presets are in `src/lib/motion.ts`.

| Preset | Use |
|---|---|
| `spring` (bounce 0, 0.4 s) | Default for layout, selection and entering content |
| `springFast` (bounce 0, 0.28 s) | Small UI: icons, tags, exits |
| `springSheet` (bounce 0.12) | Side sheets |
| `springThrow` (bounce 0.22) | Only after a gesture that carried momentum |

Guidelines:

- Animate `transform` and `opacity`; avoid animating layout properties on large trees.
- Shared highlights (stepper, nav, tabs, car class ring, seat filter) use `layoutId` inside a `LayoutGroup`.
- Booking steps slide in the direction of travel (`stepVariants` + `custom={dir}`), and leave the way they came.
- Money uses `<AnimatedMoney>`, which springs the number to its new value.
- `MotionConfig reducedMotion="user"` in `App.tsx` turns transforms off when the OS asks for reduced motion. Keep new animations compatible: no meaning should depend on motion.

## Mock backend notes

- MSW registers `public/mockServiceWorker.js`. Browsers that block service workers (some embedded webviews) fall back to an in-page `fetch` interceptor using the same handlers. See `enableMocks()` in `main.tsx`.
- Mock state lives in memory and resets on reload; only the signed-in account survives a reload (sessionStorage). Seeded fixtures to try: booking `RM-48213` (Jordan), vehicle `FRA-0019` (in maintenance), blocked customer Dana Whitfield, Priya's expired license, VIN `JTMEWRFV5SD041187`, the small MUC branch.
- The mock clock is real time. Staff bookings are seeded relative to "today" so the bookings board always looks live. `scripts/api-examples.ts` pins the clock to 2026-10-07 09:30 so generated docs don't change between runs.
- Any uploaded file is accepted as a 10-year license renewal (`POST /licenses`). A real backend will check the document.
- Mock latency is 250–600 ms on purpose, so loading states and animations get exercised.

## Deploying

Both commands build `dist/` and copy it to the R4S (`/srv/car`, served by Caddy at https://car.tomzhu.org):

- `npm run deploy:live` builds with `VITE_USE_MOCKS=false`. Caddy proxies `car.tomzhu.org/api/*` to the Spring Boot backend on the Mac (`192.168.178.155:8080`, see [backend/README.md](../backend/README.md)), so the backend has to be running there.
- `npm run deploy:demo` bakes in the MSW mocks, so no backend is needed.

For a real deploy, build with `VITE_USE_MOCKS=false` (the default in `.env.production`), serve `dist/` as static files with SPA fallback to `index.html`, and route `/api` to the backend.

## Troubleshooting

| Symptom | Fix |
|---|---|
| Page loads but every request fails, console shows `[MSW] Failed to register` | Expected in some embedded browsers; the in-page fallback takes over. If requests still fail, check `VITE_USE_MOCKS` |
| A step shows old trip data (e.g. a location that no longer exists) | Clear sessionStorage, or bump the draft key in `state/draft.tsx` |
| `npm` fails with `ENOTDIR … ~/.npm` | `~/.npm` is a symlink to an external volume that isn't mounted. Mount it, or run with `npm_config_cache=/tmp/npm-cache` |
| 422 from the real backend shows no field messages | The `fields` keys don't match the request field names; see [API.md §3](../docs/API.md#3-errors) |
| Signed in, but the next request is 401 against the real backend | The session cookie isn't sent: on another origin it needs CORS with credentials and `SameSite=None; Secure`, or proxy `/api` through the same origin |
| Staff console shows a branch you no longer have | The saved branch is checked against `/staff/me` and falls back to `defaultBranch`; clear `localStorage` key `roam.staff.branch` if needed |

## Not done yet

- No automated tests. Verification so far is type-check, build, `npm run docs:examples` (every endpoint answers as documented) and clicking through each page with mocks.
- Desktop-first layout. Phones aren't adapted beyond basic stacking.
- No sign-up, password reset or "My trips" list yet. See [API.md §11](../docs/API.md#11-open-questions) for these and the other open decisions.
