import { delay, http, HttpResponse } from 'msw'
import type {
  AvailabilityResponse, Booking, ChangeStatusRequest, CreateBookingRequest, CreateVehicleRequest, Driver, EligibilityResponse,
  InspectionRequest, InspectionResult, LoginRequest, Me, PricingPlugin, QuoteRequest, Role, SeasonBand, SimulateRequest, StaffMe,
  TimelineStep, TripQuery, UpdateBookingRequest, VehicleDetail, VehicleStatus,
} from '../api/types'
import { ACCOUNTS, ADDONS, CLASSES, DEMO_PASSWORD, LOCATIONS, PROTECTIONS, db, type Account } from './data'
import { localIso, now, today } from './clock'
import { days, driverAge, perDay, quote } from './pricing'
import { sessionAccount, signIn, signOut } from './session'

const latency = () => delay(250 + Math.random() * 350)
const err = (status: number, code: string, message: string, extra: Record<string, unknown> = {}) =>
  HttpResponse.json({ error: { code, message, ...extra } }, { status })
const invalid = (message: string, fields: Record<string, string> = {}) => err(422, 'validation_failed', message, { fields })
const notFound = (what: string) => err(404, 'not_found', `${what} not found`)
const conflict = (message: string) => err(409, 'conflict', message)

// ---- auth guards: return the account, or the error response to send ----
const RANK: Record<Role, number> = { customer: 0, staff: 1, manager: 2 }
function requireCustomer(): Account | Response {
  const a = sessionAccount()
  if (!a) return err(401, 'unauthenticated', 'Please sign in to continue.')
  if (a.role !== 'customer') return err(403, 'forbidden', 'This needs a customer account.')
  return a
}
function requireStaff(min: 'staff' | 'manager' = 'staff'): Account | Response {
  const a = sessionAccount()
  if (!a) return err(401, 'unauthenticated', 'Please sign in to continue.')
  if (a.role === 'customer' || RANK[a.role] < RANK[min]) return err(403, 'forbidden', min === 'manager' ? 'Only a manager can do this.' : 'This needs a staff account.')
  return a
}
const denied = (x: Account | Response): x is Response => x instanceof Response

// ---- pagination: the cursor is an opaque string; here it's just an offset ----
function page<T>(items: T[], url: URL, defaultLimit: number) {
  const limit = Math.min(200, Math.max(1, Number(url.searchParams.get('limit') ?? defaultLimit)))
  const offset = Number(url.searchParams.get('cursor') ?? 0) || 0
  const slice = items.slice(offset, offset + limit)
  return { slice, nextCursor: offset + limit < items.length ? String(offset + limit) : null, total: items.length }
}

function tripFrom(params: URLSearchParams): TripQuery {
  return {
    pickup: params.get('pickup') ?? 'FRA',
    dropoff: params.get('dropoff') ?? params.get('pickup') ?? 'FRA',
    from: params.get('from') ?? '2026-10-16T10:00',
    to: params.get('to') ?? '2026-10-20T10:00',
    driverAge: Number(params.get('driverAge') ?? 30),
  }
}

function validateTrip(t: TripQuery) {
  const f: Record<string, string> = {}
  if (!LOCATIONS.some((l) => l.code === t.pickup)) f.pickup = 'Choose a pick-up location from the list.'
  if (!LOCATIONS.some((l) => l.code === t.dropoff)) f.dropoff = 'Choose a return location from the list.'
  if (!(Date.parse(t.to) > Date.parse(t.from))) f.to = 'Return has to be after pick-up.'
  if (t.driverAge < 21) f.driverAge = 'Drivers must be 21 or older.'
  return f
}

const fmtDate = (iso: string) =>
  new Date(iso).toLocaleString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })

function timeline(status: Booking['status'], b: Pick<Booking, 'trip'>): TimelineStep[] {
  const order: TimelineStep['id'][] = ['reserved', 'picked_up', 'on_road', 'returned', 'closed']
  const cur = { reserved: 1, picked_up: 2, returned: 4, closed: 5, cancelled: 0 }[status]
  const labels: Record<TimelineStep['id'], [string, string]> = {
    reserved: ['Reserved', 'Confirmed'],
    picked_up: ['Picked up', fmtDate(b.trip.from)],
    on_road: ['On the road', `${days(b.trip.from, b.trip.to)} days`],
    returned: ['Returned', `${fmtDate(b.trip.to)} · ${b.trip.dropoff}`],
    closed: ['Closed', 'Hold released'],
  }
  return order.map((id, i) => ({ id, label: labels[id][0], detail: labels[id][1], state: i < cur ? 'done' : i === cur ? 'current' : 'todo' }))
}

const POLICIES = [
  { id: 'cancel', title: 'Free cancellation', body: 'Until 24 hours before pick-up. After that we charge one day.' },
  { id: 'fuel', title: 'Fuel: full to full', body: 'Return it full. Otherwise we refuel at €1.90 per litre.' },
  { id: 'late', title: 'Late return', body: '29 minutes of grace. Then €16 per hour, up to one extra day.' },
  { id: 'mileage', title: 'Mileage', body: 'Unlimited kilometres within the country of pick-up and its neighbours.' },
  { id: 'hold', title: 'Card hold', body: '€300 on your card at pick-up, released within 3 days of return.' },
]

function eligibility(driver: Driver, trip: TripQuery, account?: Account): EligibilityResponse {
  const age = driverAge(driver.dateOfBirth, trip.from)
  const expiry = driver.licenseExpiry // YYYY-MM
  const pickupMonth = trip.from.slice(0, 7)
  const returnMonth = trip.to.slice(0, 7)
  const blocked = /whitfield/i.test(driver.lastName) || /BLOCK/i.test(driver.licenseNumber)
  const card = account?.cards?.[0]
  const checks: EligibilityResponse['checks'] = [
    age < 21
      ? { id: 'age', title: 'Age', status: 'fail', detail: `${age} · drivers must be 21 or older` }
      : age < 25
        ? { id: 'age', title: 'Age', status: 'warn', detail: `${age} · young-driver fee €25 a day` }
        : { id: 'age', title: 'Age', status: 'pass', detail: '25 or older, so no young-driver fee' },
    expiry < pickupMonth
      ? { id: 'license', title: 'Driver’s license', status: 'fail', detail: `Expired in ${expiry}` }
      : expiry <= returnMonth
        ? { id: 'license', title: 'Driver’s license', status: 'warn', detail: 'Expires during the trip. Bring the renewal.' }
        : { id: 'license', title: 'Driver’s license', status: 'pass', detail: `${driver.licenseRegion} · valid until ${expiry}` },
    blocked
      ? { id: 'history', title: 'Rental history', status: 'fail', detail: 'We can’t rent to this driver right now' }
      : { id: 'history', title: 'Rental history', status: 'pass', detail: 'No issues on record' },
    card
      ? { id: 'payment', title: 'Payment card', status: 'pass', detail: `${card.brand} ending ${card.last4} can cover the €300 hold` }
      : { id: 'payment', title: 'Payment card', status: 'fail', detail: 'Add a credit card for the €300 hold' },
  ]
  const eligible = checks.every((c) => c.status !== 'fail')
  if (eligible) return { eligible, checks }
  const licenseFail = checks[1].status === 'fail'
  return {
    eligible,
    checks,
    heldUntil: localIso(new Date(Date.parse(trip.from) - 86_400_000)),
    headline: licenseFail ? 'We couldn’t confirm your license yet' : blocked ? 'We need to talk before this booking' : 'This driver can’t rent yet',
    explanation: licenseFail
      ? 'The license on file has expired. That’s usually just a renewal that hasn’t reached us. Pick whichever of these is easiest. Your car and price stay the same.'
      : blocked
        ? 'There’s an open issue on this driver’s account. Our team can sort it out by phone, or someone else can drive.'
        : 'Drivers must be 21 or older. Someone else can drive instead, and the price stays the same.',
    fixes: [
      ...(licenseFail ? [{ id: 'upload_license' as const, label: 'Upload your renewed license', description: 'A photo of the new card or the paper extension works. Takes about 2 minutes.', cta: 'Upload photo' }] : []),
      { id: 'change_driver', label: 'Let someone else drive', description: 'Swap the main driver to another person aged 21+. The price stays the same.', cta: 'Change driver' },
      { id: 'call', label: 'Talk to a person', description: 'Our team can check it by phone, every day 6:00–23:00.', cta: 'Call +49 69 5550 0199' },
    ],
  }
}

// Bookings are stored without the clock-dependent field and get it on the way out.
type StoredBooking = Omit<Booking, 'daysUntilPickup'> & { customerId: string }
const bookings = new Map<string, StoredBooking>()

function publicBooking(b: StoredBooking): Booking {
  const { customerId: _owner, ...rest } = b
  const d = Math.ceil((Date.parse(b.trip.from) - now().getTime()) / 86_400_000)
  return { ...rest, daysUntilPickup: Math.max(0, d) }
}

function makeBooking(ref: string, req: QuoteRequest, driver: Driver, customerId: string, status: Booking['status'] = 'reserved'): StoredBooking {
  const cls = CLASSES.find((c) => c.id === req.classId)!
  const pd = perDay(cls.id, req.trip)
  const loc = (code: string) => LOCATIONS.find((l) => l.code === code)!
  const b: StoredBooking = {
    ref,
    status,
    customerId,
    trip: { ...req.trip, pickupName: loc(req.trip.pickup).name, dropoffName: loc(req.trip.dropoff).name, pickupCity: loc(req.trip.pickup).city, dropoffCity: loc(req.trip.dropoff).city },
    vehicleClass: { id: cls.id, name: cls.name, exampleModel: cls.model, imageUrl: cls.image, seats: cls.seats, bags: cls.bags, transmission: 'Automatic', power: cls.power, efficiency: cls.efficiency, available: cls.stock, ...pd, oneWayFee: 0 },
    unit: 'FRA-0142',
    driver,
    protectionId: req.protectionId,
    addonIds: req.addonIds,
    quote: quote(req, ACCOUNTS.find((a) => a.id === customerId)?.tier),
    timeline: [],
    policies: POLICIES,
    pickupPoint: 'Terminal shuttle, stop 4',
  }
  b.timeline = timeline(status, b)
  return b
}

const JORDAN = ACCOUNTS[0]
bookings.set('RM-48213', makeBooking('RM-48213', { trip: { pickup: 'FRA', dropoff: 'MUC', from: '2026-10-16T10:00', to: '2026-10-20T10:00', driverAge: 35 }, classId: 'suv', protectionId: 'full', addonIds: ['gps'] }, JORDAN.driver!, JORDAN.id))

/** A customer only sees their own bookings; anyone else's ref is a 404, not a 403. */
function ownBooking(ref: string): StoredBooking | Response {
  const who = requireCustomer()
  if (denied(who)) return who
  const b = bookings.get(ref)
  return b && b.customerId === who.id ? b : notFound('Booking')
}

const branchOf = (unit: string) => unit.slice(0, 3)

function vehicleDetail(unit: string): VehicleDetail | undefined {
  const v = db.fleet.find((x) => x.unit === unit)
  if (!v) return
  const maint = v.status === 'maintenance'
  return {
    ...v,
    vin: '5TDYRKEC3PS1' + unit.replace(/\D/g, '').padStart(5, '0'),
    homeSpot: 'Lot A · Bay 9',
    nextService: `Service B at ${(Math.ceil((v.odometer + 3000) / 5000) * 5000).toLocaleString('en-GB')} km`,
    repair: maint
      ? {
          id: 'R-2291',
          readyBy: 'Sat, Oct 17',
          note: 'Shop note: rotors are fine, pads only. Parts cost €86, labour 1.2 h.',
          steps: [
            { label: 'Reported at return inspection', detail: 'Oct 14 · 16:20 · Ana K.', state: 'done' },
            { label: 'Taken off the booking calendar', detail: 'Oct 14 · 16:21 · automatic', state: 'done' },
            { label: '1 booking moved to another car', detail: 'Oct 14 · 16:25 · Ana K.', state: 'done' },
            { label: v.note.split(' · ')[0] || 'Repair in progress', detail: 'Bay 2 · parts in stock', state: 'current' },
            { label: 'Road test and sign-off', detail: '', state: 'todo' },
            { label: 'Back to Available', detail: 'Expected Sat, Oct 17', state: 'todo' },
          ],
        }
      : undefined,
    history: [
      { date: 'Oct 14', title: 'Return inspection', detail: maint ? 'Issue found, repair ticket opened' : 'No issues' },
      { date: 'Oct 9–14', title: 'RM-47730 · P. Natarajan', detail: 'FRA → FRA · 5 days' },
      { date: 'Sep 28', title: 'Service A', detail: 'Oil, filters, tire rotation' },
      { date: 'Sep 20–26', title: 'RM-46118 · H. Kim', detail: 'FRA → BER · 6 days' },
    ],
  }
}

function priceReturn(ref: string, body: InspectionRequest): InspectionResult | Response {
  const sb = db.staffBookings.find((x) => x.ref === ref)
  const b = bookings.get(ref)
  const base = b?.quote.total ?? sb?.total
  if (base === undefined || !sb) return notFound('Booking')
  const lateMin = Math.max(0, (Date.parse(body.returnedAt) - Date.parse(b?.trip.to ?? sb.to)) / 60000)
  const lines: InspectionResult['lines'] = []
  if (lateMin > 29) {
    const hours = Math.ceil((lateMin - 29) / 60)
    lines.push({ label: 'Late return', detail: `${Math.floor(lateMin / 60)} h ${Math.round(lateMin % 60)} min late · 29 min grace · ${hours} h × €16`, amount: hours * 16 })
  }
  if (body.fuelEighths < 8) {
    const litres = (8 - body.fuelEighths) * 7
    lines.push({ label: 'Refuel', detail: `${body.fuelEighths}/8 tank · ${litres} L × €1.90`, amount: Math.round(litres * 1.9 * 100) / 100 })
  }
  const damaged = body.zones.filter((z) => !z.ok)
  if (damaged.length) lines.push({ label: 'Damage assessment', detail: `${damaged.map((z) => z.zone).join(', ')} · covered by protection`, amount: 0 })
  const extra = lines.reduce((s, l) => s + l.amount, 0)
  if (extra) lines.push({ label: 'Tax on new charges', detail: '11.5%', amount: Math.round(extra * 0.115 * 100) / 100 })
  const chargeNow = Math.round(lines.reduce((s, l) => s + l.amount, 0) * 100) / 100
  return { lines, newTotal: Math.round((base + chargeNow) * 100) / 100, chargeNow }
}

export const handlers = [
  // ---- auth ----
  http.post('/api/auth/login', async ({ request }) => {
    await delay(500)
    const { email, password } = (await request.json()) as LoginRequest
    const f: Record<string, string> = {}
    if (!email?.trim()) f.email = 'Enter your email address.'
    if (!password) f.password = 'Enter your password.'
    if (Object.keys(f).length) return invalid('Fill in both fields.', f)
    const a = ACCOUNTS.find((x) => x.email === email.trim().toLowerCase())
    if (!a || password !== DEMO_PASSWORD) return err(401, 'invalid_credentials', 'That email and password don’t match.')
    signIn(a)
    return HttpResponse.json({ role: a.role })
  }),

  http.post('/api/auth/logout', async () => {
    await delay(150)
    signOut()
    return new HttpResponse(null, { status: 204 })
  }),

  http.get('/api/me', async () => {
    await delay(150)
    const a = requireCustomer()
    if (denied(a)) return a
    const me: Me = { id: a.id, firstName: a.firstName, lastName: a.lastName, email: a.email, tier: a.tier!, driver: a.driver!, cards: a.cards ?? [] }
    return HttpResponse.json(me)
  }),

  http.get('/api/staff/me', async () => {
    await delay(150)
    const a = requireStaff()
    if (denied(a)) return a
    const me: StaffMe = {
      id: a.id,
      name: `${a.firstName} ${a.lastName}`,
      initials: `${a.firstName[0]}${a.lastName[0]}`,
      role: a.role as StaffMe['role'],
      branches: LOCATIONS.filter((l) => a.branches!.includes(l.code)),
      defaultBranch: a.branches![0],
    }
    return HttpResponse.json(me)
  }),

  // ---- customer ----
  http.get('/api/locations', async () => {
    await latency()
    return HttpResponse.json(LOCATIONS)
  }),

  http.get('/api/availability', async ({ request }) => {
    await latency()
    const trip = tripFrom(new URL(request.url).searchParams)
    const errs = validateTrip(trip)
    if (Object.keys(errs).length) return invalid('Some trip details need a look.', errs)
    const n = days(trip.from, trip.to)
    const classes = CLASSES.map((c) => {
      const pd = perDay(c.id, trip)
      const oneWay = trip.pickup === trip.dropoff ? 0 : quote({ trip, classId: c.id, protectionId: 'basic', addonIds: [] }).lines.find((l) => l.pluginId === 'oneway')?.amount ?? 0
      return {
        id: c.id, name: c.name, exampleModel: c.model, imageUrl: c.image, seats: c.seats, bags: c.bags, transmission: 'Automatic', power: c.power,
        efficiency: c.efficiency, available: c.stock, ...pd, oneWayFee: oneWay,
        badge: c.id === 'suv' ? { kind: 'best' as const, label: 'Best fit for 2 + luggage' } : c.stock > 0 && c.stock <= 3 ? { kind: 'scarce' as const, label: `Only ${c.stock} left` } : undefined,
      }
    })
    const power = { gas: 0, hybrid: 0, electric: 0 }
    for (const c of CLASSES) power[c.power] += c.stock
    const res: AvailabilityResponse = {
      currency: 'EUR',
      trip,
      days: n,
      classes,
      facets: { power, pickupPoint: [{ id: 'shuttle', label: 'Terminal shuttle', count: 48 }, { id: 'walk', label: 'Walk to the lot', count: 5 }] },
    }
    return HttpResponse.json(res)
  }),

  http.get('/api/catalog', async () => {
    await latency()
    return HttpResponse.json({ protections: PROTECTIONS, addons: ADDONS, policies: POLICIES })
  }),

  http.post('/api/quotes', async ({ request }) => {
    await delay(180)
    const body = (await request.json()) as QuoteRequest
    const errs = validateTrip(body.trip)
    if (Object.keys(errs).length) return invalid('Some trip details need a look.', errs)
    return HttpResponse.json(quote(body))
  }),

  http.post('/api/eligibility', async ({ request }) => {
    await delay(700)
    const who = requireCustomer()
    if (denied(who)) return who
    const { driver, trip } = (await request.json()) as { driver: Driver; trip: TripQuery }
    const f: Record<string, string> = {}
    if (!driver.firstName?.trim()) f.firstName = 'Enter the first name on the license.'
    if (!driver.lastName?.trim()) f.lastName = 'Enter the last name on the license.'
    if (!/^\d{4}-\d{2}-\d{2}$/.test(driver.dateOfBirth ?? '')) f.dateOfBirth = 'Use the format YYYY-MM-DD.'
    if (!driver.licenseNumber?.trim()) f.licenseNumber = 'Enter the license number.'
    if (!/^\d{4}-\d{2}$/.test(driver.licenseExpiry ?? '')) f.licenseExpiry = 'Use the format YYYY-MM.'
    if (!driver.phone?.trim()) f.phone = 'We need a phone number in case your flight is late.'
    if (Object.keys(f).length) return invalid('A few details are missing.', f)
    return HttpResponse.json(eligibility(driver, trip, who))
  }),

  http.post('/api/licenses', async ({ request }) => {
    await delay(1200)
    const who = requireCustomer()
    if (denied(who)) return who
    const form = await request.formData()
    const file = form.get('file')
    const licenseNumber = String(form.get('licenseNumber') ?? '')
    if (!(file instanceof File)) return invalid('Choose a photo of your license.', { file: 'Choose a photo or PDF of your license.' })
    if (!/^(image\/(jpeg|png|heic|webp)|application\/pdf)$/.test(file.type)) return invalid('That file type isn’t supported.', { file: 'Use a JPG, PNG, HEIC or PDF.' })
    if (file.size > 10 * 1024 * 1024) return invalid('That file is too big.', { file: 'Keep it under 10 MB.' })
    // A real backend would check the document; the mock treats any upload as a 10-year renewal.
    const year = now().getFullYear() + 10
    const renewed = { licenseNumber: licenseNumber || who.driver!.licenseNumber, licenseRegion: who.driver!.licenseRegion, licenseExpiry: `${year}-${String(now().getMonth() + 1).padStart(2, '0')}` }
    who.driver = { ...who.driver!, ...renewed }
    return HttpResponse.json({ status: 'verified', ...renewed })
  }),

  http.post('/api/bookings', async ({ request }) => {
    await delay(900)
    const who = requireCustomer()
    if (denied(who)) return who
    const body = (await request.json()) as CreateBookingRequest
    if (!body.acceptedTerms) return invalid('Please accept the rental terms.', { acceptedTerms: 'Tick the box to accept the terms.' })
    const e = eligibility(body.driver, body.trip, who)
    if (!e.eligible) return err(409, 'not_eligible', e.headline!)
    // Re-price on the server with the age from the license, never the client's numbers.
    const trip = { ...body.trip, driverAge: driverAge(body.driver.dateOfBirth, body.trip.from) }
    const fresh = quote({ trip, classId: body.classId, protectionId: body.protectionId, addonIds: body.addonIds }, who.tier)
    const seen = db.quotes.get(body.quoteId)
    if (!seen || Math.abs(seen.total - fresh.total) >= 0.005)
      return err(409, 'price_changed', seen ? `The price changed from €${seen.total.toFixed(2)} to €${fresh.total.toFixed(2)}.` : 'Your quote has expired. Here’s the current price.', { quote: fresh })
    const ref = `RM-${48300 + bookings.size}`
    const b = makeBooking(ref, { ...body, trip }, body.driver, who.id)
    bookings.set(ref, b)
    return HttpResponse.json(publicBooking(b), { status: 201 })
  }),

  http.get('/api/bookings/:ref', async ({ params }) => {
    await latency()
    const b = ownBooking(params.ref as string)
    return b instanceof Response ? b : HttpResponse.json(publicBooking(b))
  }),

  http.patch('/api/bookings/:ref', async ({ params, request }) => {
    await delay(300)
    const b = ownBooking(params.ref as string)
    if (b instanceof Response) return b
    if (b.status !== 'reserved') return conflict('This booking can’t be changed any more.')
    const patch = (await request.json()) as UpdateBookingRequest
    const req: QuoteRequest = {
      trip: { ...b.trip, to: patch.to ?? b.trip.to },
      classId: b.vehicleClass.id,
      protectionId: patch.protectionId ?? b.protectionId,
      addonIds: patch.addonIds ?? b.addonIds,
    }
    if (!(Date.parse(req.trip.to) > Date.parse(req.trip.from))) return invalid('Return has to be after pick-up.', { to: 'Pick a later return.' })
    const next = makeBooking(b.ref, req, b.driver, b.customerId, b.status)
    bookings.set(b.ref, next)
    return HttpResponse.json(publicBooking(next))
  }),

  http.post('/api/bookings/:ref/cancel', async ({ params }) => {
    await delay(600)
    const b = ownBooking(params.ref as string)
    if (b instanceof Response) return b
    if (b.status !== 'reserved') return conflict('Only reserved bookings can be cancelled here.')
    b.status = 'cancelled'
    b.timeline = timeline('cancelled', b)
    return HttpResponse.json(publicBooking(b))
  }),

  // ---- staff: fleet ----
  http.get('/api/staff/fleet', async ({ request }) => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    const url = new URL(request.url)
    const q = url.searchParams
    const location = q.get('location') ?? ''
    if (!who.branches!.includes(location)) return err(403, 'forbidden', `You don’t have access to ${location || 'that branch'}.`)
    const search = (q.get('search') ?? '').toLowerCase()
    const inBranch = db.fleet.filter((v) => branchOf(v.unit) === location)
    const matching = inBranch
      .filter((v) => !search || `${v.unit} ${v.plate} ${v.model}`.toLowerCase().includes(search))
      .filter((v) => !q.get('classId') || v.classId === q.get('classId'))
      .filter((v) => !q.get('status') || v.status === q.get('status'))
    const counts = { available: 0, reserved: 0, on_rent: 0, maintenance: 0, retired: 0 } as Record<VehicleStatus, number>
    for (const v of inBranch) counts[v.status]++
    const p = page(matching, url, 50)
    return HttpResponse.json({ location: LOCATIONS.find((l) => l.code === location), counts, vehicles: p.slice, nextCursor: p.nextCursor, total: p.total })
  }),

  http.get('/api/staff/fleet/:unit', async ({ params }) => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    const d = vehicleDetail(params.unit as string)
    return d ? HttpResponse.json(d) : notFound('Vehicle')
  }),

  http.patch('/api/staff/fleet/:unit/status', async ({ params, request }) => {
    await delay(350)
    const who = requireStaff()
    if (denied(who)) return who
    const v = db.fleet.find((x) => x.unit === params.unit)
    if (!v) return notFound('Vehicle')
    const { status, reason } = (await request.json()) as ChangeStatusRequest
    if (v.status === 'retired') return conflict(`${v.unit} is retired.`)
    if (v.status === 'on_rent' && status === 'available') return conflict(`${v.unit} is still on rent. Check it in through Bookings first.`)
    if (status === 'maintenance' && !reason?.trim()) return invalid('Say what needs fixing.', { reason: 'Describe the issue for the shop.' })
    v.status = status
    v.note = status === 'maintenance' ? `${reason} · ticket opened` : status === 'available' ? 'Lot B · Bay 1' : status === 'retired' ? 'Retired today' : v.note
    return HttpResponse.json(v)
  }),

  http.get('/api/staff/vin/:vin', async ({ params }) => {
    await delay(500)
    const who = requireStaff()
    if (denied(who)) return who
    const vin = String(params.vin).toUpperCase()
    if (!/^[A-HJ-NPR-Z0-9]{17}$/.test(vin)) return invalid('That VIN doesn’t look right.', { vin: 'A VIN is 17 letters and digits, without I, O or Q.' })
    return HttpResponse.json({ vin, model: 'Toyota RAV4 Hybrid XLE', year: 2025, suggestedClassId: 'suv', seats: 5, bags: 4, imageUrl: '/cars/rav4.jpg' })
  }),

  http.post('/api/staff/fleet', async ({ request }) => {
    await delay(600)
    const who = requireStaff()
    if (denied(who)) return who
    const b = (await request.json()) as CreateVehicleRequest & { location: string }
    const f: Record<string, string> = {}
    if (!/^[A-HJ-NPR-Z0-9]{17}$/.test(b.vin)) f.vin = 'A VIN is 17 letters and digits, without I, O or Q.'
    if (!b.plate.trim()) f.plate = 'Enter the plate.'
    if (db.fleet.some((v) => v.plate === b.plate.trim().toUpperCase())) f.plate = 'Another car already has this plate.'
    if (!who.branches!.includes(b.location)) f.location = 'Pick one of your branches.'
    if (Object.keys(f).length) return invalid('Check the highlighted fields.', f)
    const cls = CLASSES.find((c) => c.id === b.classId)!
    const v = { unit: `${b.location}-0${400 + db.fleet.length}`, model: 'Toyota RAV4', year: 2025, classId: b.classId, className: cls.name, plate: b.plate.trim().toUpperCase(), status: (b.availableImmediately ? 'available' : 'maintenance') as VehicleStatus, note: b.availableImmediately ? b.homeSpot : 'Intake inspection', odometer: b.odometer, imageUrl: '/cars/rav4.jpg', electric: false }
    db.fleet.unshift(v)
    return HttpResponse.json(v, { status: 201 })
  }),

  // ---- staff: customers ----
  http.get('/api/staff/customers', async ({ request }) => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    const url = new URL(request.url)
    const s = (url.searchParams.get('search') ?? '').toLowerCase()
    const p = page(db.customers.filter((c) => c.name.toLowerCase().includes(s)), url, 25)
    return HttpResponse.json({ customers: p.slice, nextCursor: p.nextCursor, total: p.total })
  }),

  http.post('/api/staff/customers/:id/unblock', async ({ params, request }) => {
    await delay(500)
    const who = requireStaff('manager')
    if (denied(who)) return who
    const c = db.customers.find((x) => x.id === params.id)
    if (!c) return notFound('Customer')
    const { note } = (await request.json()) as { note: string }
    if (!note?.trim() || note.trim().length < 10) return invalid('Add a note of at least 10 characters.', { note: 'Explain why the block is lifted.' })
    c.result = 'review'
    c.checks.history = { status: 'warn', label: 'Block lifted' }
    c.audit.unshift({ at: 'Just now', by: `${who.firstName} ${who.lastName[0]}.`, text: `Block lifted: ${note}` })
    return HttpResponse.json(c)
  }),

  // ---- staff: pricing ----
  http.get('/api/staff/pricing/plugins', async () => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    return HttpResponse.json(db.plugins)
  }),

  http.put('/api/staff/pricing/plugins', async ({ request }) => {
    await delay(500)
    const who = requireStaff('manager')
    if (denied(who)) return who
    const { plugins } = (await request.json()) as { plugins: Pick<PricingPlugin, 'id' | 'enabled'>[] }
    if (plugins[0]?.id !== 'base') return invalid('Class base rate has to run first.', { order: 'Move “Class base rate” back to the top.' })
    const tIdx = plugins.findIndex((p) => p.id === 'tax')
    if (tIdx !== plugins.length - 1 && plugins.slice(tIdx + 1).some((p) => p.enabled)) return invalid('Taxes have to run last.', { order: 'Move “Taxes & airport fees” to the bottom.' })
    db.plugins = plugins.map((p) => ({ ...db.plugins.find((x) => x.id === p.id)!, enabled: p.enabled }))
    return HttpResponse.json(db.plugins)
  }),

  http.get('/api/staff/pricing/plugins/season/bands', async () => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    return HttpResponse.json(db.seasons)
  }),

  http.put('/api/staff/pricing/plugins/season/bands', async ({ request }) => {
    await delay(400)
    const who = requireStaff('manager')
    if (denied(who)) return who
    const { bands } = (await request.json()) as { bands: SeasonBand[] }
    const bad = bands.find((b) => !(b.multiplier >= 0.5 && b.multiplier <= 2))
    if (bad) return invalid('Multipliers must be between 0.50 and 2.00.', { [bad.id]: 'Between 0.50 and 2.00' })
    db.seasons = bands
    return HttpResponse.json(bands)
  }),

  http.post('/api/staff/pricing/simulate', async ({ request }) => {
    await delay(200)
    const who = requireStaff()
    if (denied(who)) return who
    const body = (await request.json()) as SimulateRequest
    return HttpResponse.json(quote(body, body.tier))
  }),

  // ---- staff: bookings ----
  http.get('/api/staff/bookings', async ({ request }) => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    const q = new URL(request.url).searchParams
    const location = q.get('location') ?? who.branches![0]
    if (!who.branches!.includes(location)) return err(403, 'forbidden', `You don’t have access to ${location}.`)
    const stage = q.get('stage')
    const here = db.staffBookings.filter((b) => b.pickup === location || b.dropoff === location)
    return HttpResponse.json({
      location: LOCATIONS.find((l) => l.code === location),
      date: today(),
      counts: {
        pickups: here.filter((b) => b.stage === 'reserved').length,
        on_road: here.filter((b) => b.stage === 'on_road').length,
        returns_due: here.filter((b) => b.stage === 'on_road' && b.to.startsWith(today())).length,
        to_inspect: here.filter((b) => b.stage === 'returned').length,
        closed_week: here.filter((b) => b.stage === 'closed').length,
      },
      bookings: here.filter((b) => !stage || b.stage === stage).map(({ unit: _u, pickup: _p, dropoff: _d, from: _f, to: _t, returnedAt: _r, ...row }) => row),
    })
  }),

  http.get('/api/staff/bookings/:ref', async ({ params }) => {
    await latency()
    const who = requireStaff()
    if (denied(who)) return who
    const sb = db.staffBookings.find((x) => x.ref === params.ref)
    return sb ? HttpResponse.json({ ...sb, now: localIso(now()) }) : notFound('Booking')
  }),

  http.post('/api/staff/bookings/:ref/inspection', async ({ params, request }) => {
    await delay(400)
    const who = requireStaff()
    if (denied(who)) return who
    const r = priceReturn(params.ref as string, (await request.json()) as InspectionRequest)
    return r instanceof Response ? r : HttpResponse.json(r)
  }),

  http.post('/api/staff/bookings/:ref/checkout', async ({ params }) => {
    await delay(500)
    const who = requireStaff()
    if (denied(who)) return who
    const sb = db.staffBookings.find((x) => x.ref === params.ref)
    if (!sb) return notFound('Booking')
    if (sb.stage !== 'reserved') return conflict(`${sb.ref} is not waiting for pick-up.`)
    sb.stage = 'on_road'
    sb.when = 'Picked up just now'
    const b = bookings.get(sb.ref)
    if (b) {
      b.status = 'picked_up'
      b.timeline = timeline('picked_up', b)
    }
    return HttpResponse.json({ ref: sb.ref, stage: sb.stage })
  }),

  http.post('/api/staff/bookings/:ref/close', async ({ params, request }) => {
    await delay(700)
    const who = requireStaff()
    if (denied(who)) return who
    const sb = db.staffBookings.find((x) => x.ref === params.ref)
    if (!sb) return notFound('Booking')
    if (sb.stage === 'closed') return conflict(`${sb.ref} is already closed.`)
    // Recompute from the submitted inspection; never trust an earlier preview.
    const r = priceReturn(sb.ref, (await request.json()) as InspectionRequest)
    if (r instanceof Response) return r
    sb.stage = 'closed'
    sb.total = r.newTotal
    sb.when = `Closed · ${r.chargeNow ? `€${r.chargeNow.toFixed(2)} charged` : 'nothing extra charged'}`
    const b = bookings.get(sb.ref)
    if (b) {
      b.status = 'closed'
      b.timeline = timeline('closed', b)
    }
    return HttpResponse.json(b ? publicBooking(b) : { ref: sb.ref, status: 'closed', total: r.newTotal })
  }),
]
