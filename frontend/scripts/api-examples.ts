// Calls every mock endpoint and writes real request/response pairs to docs/api-examples.json,
// then renders them into docs/API.md between <!-- ex:name --> and <!-- /ex --> markers.
// Run after changing the contract: `npm run docs:examples`.
import { readFileSync, writeFileSync } from 'node:fs'

// Pin the mock clock so the generated docs are identical on every run.
;(globalThis as { __MOCK_NOW__?: string }).__MOCK_NOW__ = '2026-10-07T09:30'

const { getResponse } = await import('msw')
const { handlers } = await import('../src/mocks/handlers')

type Example = { method: string; path: string; body?: unknown; form?: Record<string, string>; status: number; response: unknown }
const out: Record<string, Example> = {}

async function call(name: string, method: string, path: string, body?: unknown, form?: FormData) {
  const req = new Request(`http://localhost${path}`, {
    method,
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: form ?? (body ? JSON.stringify(body) : undefined),
  })
  const res = await getResponse(handlers, req, { baseUrl: 'http://localhost' })
  if (!res) throw new Error(`No handler for ${method} ${path}`)
  const text = await res.text()
  const formShape = form ? Object.fromEntries([...form.entries()].map(([k, v]) => [k, typeof v === 'string' ? v : `<${v.type}, ${v.size} bytes>`])) : undefined
  out[name] = { method, path, body, form: formShape, status: res.status, response: text ? JSON.parse(text) : null }
  console.log(res.status, method, path)
  return out[name].response as Record<string, any>
}

const trip = { pickup: 'FRA', dropoff: 'MUC', from: '2026-10-16T10:00', to: '2026-10-20T10:00', driverAge: 35 }
const driver = { firstName: 'Jordan', lastName: 'Reyes', dateOfBirth: '1991-04-12', phone: '+49 69 5550 1480', licenseNumber: 'B072RX49104', licenseRegion: 'Germany', licenseExpiry: '2029-03' }
const quoteReq = { trip, classId: 'suv', protectionId: 'full', addonIds: ['gps'] }
const zones = ['Front', 'Driver side', 'Rear', 'Passenger side', 'Glass and tires', 'Interior'].map((zone) => ({ zone, ok: true }))
const inspection = { returnedAt: '2026-10-20T11:40', fuelEighths: 7, odometer: 12861, zones }

// ---- auth ----
await call('me_401', 'GET', '/api/me')
await call('login_401', 'POST', '/api/auth/login', { email: 'jordan@roam.test', password: 'wrong' })
await call('login', 'POST', '/api/auth/login', { email: 'jordan@roam.test', password: 'roam-demo' })
await call('me', 'GET', '/api/me')

// ---- customer (signed in as Jordan, Gold) ----
await call('locations', 'GET', '/api/locations')
await call('availability', 'GET', `/api/availability?${new URLSearchParams({ ...trip, driverAge: String(trip.driverAge) })}`)
await call('availability_422', 'GET', '/api/availability?pickup=FRA&dropoff=XXX&from=2026-10-20T10:00&to=2026-10-16T10:00&driverAge=19')
await call('catalog', 'GET', '/api/catalog')
const q = await call('quote', 'POST', '/api/quotes', quoteReq)
await call('eligibility_ok', 'POST', '/api/eligibility', { driver, trip })
await call('eligibility_fail', 'POST', '/api/eligibility', { driver: { ...driver, licenseExpiry: '2026-09' }, trip })
await call('eligibility_422', 'POST', '/api/eligibility', { driver: { ...driver, firstName: '', dateOfBirth: '12/04/1991' }, trip })
const upload = new FormData()
upload.append('file', new File([new Uint8Array(2048)], 'license.jpg', { type: 'image/jpeg' }))
upload.append('licenseNumber', 'B072RX49104')
await call('license_upload', 'POST', '/api/licenses', undefined, upload)
const bad = new FormData()
bad.append('file', new File(['hello'], 'license.txt', { type: 'text/plain' }))
await call('license_upload_422', 'POST', '/api/licenses', undefined, bad)
await call('booking_create_422', 'POST', '/api/bookings', { ...quoteReq, quoteId: q.quoteId, driver, acceptedTerms: false })
await call('booking_create_409', 'POST', '/api/bookings', { ...quoteReq, quoteId: q.quoteId, driver: { ...driver, licenseExpiry: '2026-09' }, acceptedTerms: true })
// The quote assumed age 35; the license says 22, so the server adds the young-driver fee and refuses the old price.
await call('booking_price_changed', 'POST', '/api/bookings', { ...quoteReq, quoteId: q.quoteId, driver: { ...driver, dateOfBirth: '2004-05-01' }, acceptedTerms: true })
const created = await call('booking_create', 'POST', '/api/bookings', { ...quoteReq, quoteId: q.quoteId, driver, acceptedTerms: true })
await call('booking_get', 'GET', '/api/bookings/RM-48213')
await call('booking_404', 'GET', '/api/bookings/RM-00000')
await call('booking_patch', 'PATCH', `/api/bookings/${created.ref}`, { addonIds: ['gps', 'child_seat'] })
await call('booking_cancel', 'POST', `/api/bookings/${created.ref}/cancel`)
await call('logout', 'POST', '/api/auth/logout')

// ---- staff (Ana is staff, Lena is a manager) ----
await call('staff_me_401', 'GET', '/api/staff/me')
await call('auth_staff', 'POST', '/api/auth/login', { email: 'ana@roam.test', password: 'roam-demo' })
await call('staff_me', 'GET', '/api/staff/me')
await call('fleet', 'GET', '/api/staff/fleet?location=FRA&status=available&limit=4')
await call('fleet_page2', 'GET', '/api/staff/fleet?location=FRA&status=available&limit=4&cursor=4')
await call('fleet_403', 'GET', '/api/staff/fleet?location=BER')
await call('vehicle', 'GET', '/api/staff/fleet/FRA-0019')
await call('vehicle_status', 'PATCH', '/api/staff/fleet/FRA-0203/status', { status: 'reserved' })
await call('vehicle_status_422', 'PATCH', '/api/staff/fleet/FRA-0156/status', { status: 'maintenance' })
await call('vehicle_status_409', 'PATCH', '/api/staff/fleet/FRA-0087/status', { status: 'available' })
await call('vin', 'GET', '/api/staff/vin/JTMEWRFV5SD041187')
await call('vehicle_create', 'POST', '/api/staff/fleet', { location: 'FRA', vin: 'JTMEWRFV5SD041187', classId: 'suv', plate: 'F-LT 662', homeSpot: 'Lot B · Bay 21', odometer: 18, availableImmediately: false })
await call('customers', 'GET', '/api/staff/customers?limit=3')
await call('unblock_403', 'POST', '/api/staff/customers/c4/unblock', { note: 'Damage paid in full on Oct 5, receipt R-118.' })
await call('plugins', 'GET', '/api/staff/pricing/plugins')
await call('seasons', 'GET', '/api/staff/pricing/plugins/season/bands')
await call('simulate', 'POST', '/api/staff/pricing/simulate', { ...quoteReq, trip: { ...trip, driverAge: 22 }, tier: 'silver' })
await call('staff_bookings', 'GET', '/api/staff/bookings?location=FRA&stage=returned')
await call('staff_booking', 'GET', '/api/staff/bookings/RM-48011')
await call('checkout', 'POST', '/api/staff/bookings/RM-48190/checkout')
await call('inspection', 'POST', '/api/staff/bookings/RM-48213/inspection', inspection)
await call('close', 'POST', '/api/staff/bookings/RM-48213/close', inspection)
await call('logout_staff', 'POST', '/api/auth/logout')
await call('auth_manager', 'POST', '/api/auth/login', { email: 'lena@roam.test', password: 'roam-demo' })
await call('unblock_422', 'POST', '/api/staff/customers/c4/unblock', { note: 'ok' })
await call('unblock', 'POST', '/api/staff/customers/c4/unblock', { note: 'Damage paid in full on Oct 5, receipt R-118.' })
await call('plugins_put_422', 'PUT', '/api/staff/pricing/plugins', { plugins: [{ id: 'season', enabled: true }, { id: 'base', enabled: true }] })

writeFileSync(new URL('../../docs/api-examples.json', import.meta.url), JSON.stringify(out, null, 2) + '\n')
console.log(`wrote ${Object.keys(out).length} examples`)

// ---- render into docs/API.md ----
// Long lists are trimmed to keep the doc readable; api-examples.json keeps everything.
const TRIM: Record<string, number> = { classes: 2, vehicles: 2, policies: 2, history: 2, steps: 3, timeline: 5, audit: 2, branches: 2 }
function trim(v: unknown, key = ''): unknown {
  if (Array.isArray(v)) {
    const keep = TRIM[key] ?? Infinity
    const items = v.slice(0, keep).map((x) => trim(x))
    return v.length > keep ? [...items, `… ${v.length - keep} more`] : items
  }
  if (v && typeof v === 'object') return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, trim(x, k)]))
  return v
}
const apiMd = new URL('../../docs/API.md', import.meta.url)
let md = readFileSync(apiMd, 'utf8')
const used = new Set<string>()
md = md.replace(/<!-- ex:(\w+) -->[\s\S]*?<!-- \/ex -->/g, (_m, name: string) => {
  const ex = out[name]
  if (!ex) throw new Error(`API.md references unknown example "${name}"`)
  used.add(name)
  const req = ['```http', `${ex.method} ${decodeURIComponent(ex.path)}`]
  if (ex.body) req.push('Content-Type: application/json', '', JSON.stringify(ex.body, null, 2))
  if (ex.form) req.push('Content-Type: multipart/form-data', '', ...Object.entries(ex.form).map(([k, v]) => `${k}: ${v}`))
  req.push('```')
  const res = ['```json', `// ${ex.status}`, ...(ex.response === null ? [] : [JSON.stringify(trim(ex.response), null, 2)]), '```']
  return [`<!-- ex:${name} -->`, ...req, ...res, '<!-- /ex -->'].join('\n')
})
writeFileSync(apiMd, md)
const unused = Object.keys(out).filter((k) => !used.has(k) && !/^(logout|auth_)/.test(k))
console.log('rendered examples into docs/API.md' + (unused.length ? ` · not referenced: ${unused.join(', ')}` : ''))
