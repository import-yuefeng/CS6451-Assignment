// Seed data for the mock backend. Only used when VITE_USE_MOCKS=true.
import type {
  Addon, ClassId, Customer, Driver, Location, LoyaltyTier, PricingPlugin, Protection, Quote, Role, SeasonBand,
  StaffBookingDetail, Vehicle, VehicleStatus,
} from '../api/types'
import { addDays, today } from './clock'

export const LOCATIONS: Location[] = [
  { code: 'FRA', name: 'Frankfurt Airport', city: 'Frankfurt' },
  { code: 'MUC', name: 'Munich Airport', city: 'Munich' },
  { code: 'BER', name: 'Berlin Brandenburg Airport', city: 'Berlin' },
  { code: 'AMS', name: 'Amsterdam Schiphol', city: 'Amsterdam' },
]

export interface ClassSeed {
  id: ClassId
  name: string
  model: string
  image: string
  base: number
  seats: number
  bags: number
  power: 'gas' | 'hybrid' | 'electric'
  efficiency: string
  stock: number
}

export const CLASSES: ClassSeed[] = [
  { id: 'compact', name: 'Compact', model: 'Volkswagen Golf', image: '/cars/golf.jpg', base: 42, seats: 5, bags: 2, power: 'gas', efficiency: 'Petrol · 6.9 L/100 km', stock: 22 },
  { id: 'midsize', name: 'Midsize', model: 'Tesla Model 3', image: '/cars/model3.jpg', base: 58, seats: 5, bags: 2, power: 'electric', efficiency: 'Electric · 438 km', stock: 9 },
  { id: 'suv', name: 'SUV', model: 'Toyota RAV4', image: '/cars/rav4.jpg', base: 64, seats: 5, bags: 4, power: 'hybrid', efficiency: 'Hybrid · 6.0 L/100 km', stock: 14 },
  { id: 'premium', name: 'Premium', model: 'BMW 5 Series', image: '/cars/bmw5.jpg', base: 96, seats: 5, bags: 3, power: 'gas', efficiency: 'Petrol · 8.4 L/100 km', stock: 3 },
  { id: 'minivan', name: 'Minivan', model: 'Toyota Sienna', image: '/cars/sienna.jpg', base: 78, seats: 8, bags: 5, power: 'hybrid', efficiency: 'Hybrid · 6.5 L/100 km', stock: 0 },
  { id: 'convertible', name: 'Convertible', model: 'Ford Mustang', image: '/cars/mustang.jpg', base: 88, seats: 4, bags: 2, power: 'gas', efficiency: 'Petrol · 9.8 L/100 km', stock: 5 },
]

export const PROTECTIONS: Protection[] = [
  { id: 'basic', name: 'Basic', description: 'Third-party liability only. You pay up to €2,500 for damage.', perDay: 0 },
  { id: 'standard', name: 'Standard', description: 'Collision damage waiver. You pay up to €500.', perDay: 16 },
  { id: 'full', name: 'Full cover', description: 'Zero deductible, glass and tires, roadside assistance.', perDay: 28 },
]

export const ADDONS: Addon[] = [
  { id: 'gps', name: 'GPS navigation', description: 'Offline maps, lane guidance', perDay: 9 },
  { id: 'child_seat', name: 'Child seat', description: 'Forward-facing, ages 1–4', perDay: 12 },
  { id: 'extra_driver', name: 'Additional driver', description: 'Must pass the same checks', perDay: 15 },
]

export const ONE_WAY: Record<string, number> = { 'FRA>MUC': 95, 'MUC>FRA': 95, 'FRA>BER': 120, 'BER>FRA': 120, 'FRA>AMS': 45, 'AMS>FRA': 45, 'MUC>BER': 140, 'BER>MUC': 140 }
export const TAX: Record<string, number> = { FRA: 0.115, MUC: 0.1225, BER: 0.1, AMS: 0.105 }

export const db = {
  plugins: [
    { id: 'base', name: 'Class base rate', kind: 'base', summary: 'Compact €42 → Convertible €88 a day', enabled: true, draft: false },
    { id: 'season', name: 'Season calendar', kind: 'multiplier', summary: '5 bands · 0.90 to 1.30', enabled: true, draft: false },
    { id: 'length', name: 'Rental length tiers', kind: 'multiplier', summary: '3–6 days ×0.95 · 7+ days ×0.85', enabled: true, draft: false },
    { id: 'loyalty', name: 'Loyalty tier', kind: 'multiplier', summary: 'Silver ×0.95 · Gold ×0.90', enabled: true, draft: false },
    { id: 'young', name: 'Young driver', kind: 'per_day', summary: 'Ages 21–24 · +€25 a day', enabled: true, draft: false },
    { id: 'oneway', name: 'One-way drop-off', kind: 'fee', summary: 'Route table · 8 routes', enabled: true, draft: false },
    { id: 'addons', name: 'Add-ons & protection', kind: 'per_day', summary: 'GPS, seats, drivers, 3 cover tiers', enabled: true, draft: false },
    { id: 'tax', name: 'Taxes & airport fees', kind: 'tax', summary: 'By pick-up branch · FRA 11.5%', enabled: true, draft: false },
    { id: 'flash', name: 'Weekend flash sale', kind: 'multiplier', summary: 'Draft · Fri–Sun ×0.85', enabled: false, draft: true },
  ] as PricingPlugin[],
  seasons: [
    { id: 's1', name: 'Winter', start: '01-06', end: '03-14', multiplier: 0.9 },
    { id: 's2', name: 'Spring break', start: '03-15', end: '04-12', multiplier: 1.15 },
    { id: 's3', name: 'Summer', start: '06-01', end: '08-31', multiplier: 1.25 },
    { id: 's4', name: 'Autumn shoulder', start: '09-01', end: '11-20', multiplier: 1.1 },
    { id: 's5', name: 'Holidays', start: '11-21', end: '01-05', multiplier: 1.3 },
  ] as SeasonBand[],
  fleet: [] as Vehicle[],
  customers: [] as Customer[],
  staffBookings: [] as Omit<StaffBookingDetail, 'now'>[],
  /** Quotes we've handed out, so POST /bookings can tell when the price moved. */
  quotes: new Map<string, Quote>(),
}

// ---- demo accounts (mock only; documented in frontend/DEVELOPMENT.md) ----
export const DEMO_PASSWORD = 'roam-demo'

export interface Account {
  id: string
  email: string
  role: Role
  firstName: string
  lastName: string
  tier?: LoyaltyTier
  driver?: Driver
  cards?: { brand: string; last4: string }[]
  branches?: string[]
}

export const ACCOUNTS: Account[] = [
  {
    id: 'c1', email: 'jordan@roam.test', role: 'customer', firstName: 'Jordan', lastName: 'Reyes', tier: 'gold',
    driver: { firstName: 'Jordan', lastName: 'Reyes', dateOfBirth: '1991-04-12', phone: '+49 69 5550 1480', licenseNumber: 'B072RX49104', licenseRegion: 'Germany', licenseExpiry: '2029-03' },
    cards: [{ brand: 'Visa', last4: '4417' }],
  },
  {
    // License on file has expired: walks through the not-eligible → upload flow.
    id: 'c2', email: 'priya@roam.test', role: 'customer', firstName: 'Priya', lastName: 'Natarajan', tier: 'silver',
    driver: { firstName: 'Priya', lastName: 'Natarajan', dateOfBirth: '1985-02-03', phone: '+31 20 555 0193', licenseNumber: 'NL5521904', licenseRegion: 'Netherlands', licenseExpiry: '2026-09' },
    cards: [{ brand: 'Amex', last4: '1009' }],
  },
  { id: 's1', email: 'ana@roam.test', role: 'staff', firstName: 'Ana', lastName: 'Kovač', branches: ['FRA', 'MUC'] },
  { id: 's2', email: 'lena@roam.test', role: 'manager', firstName: 'Lena', lastName: 'Brandt', branches: ['FRA', 'MUC', 'BER', 'AMS'] },
]

// ---- fleet: the 10 named cars from the design, padded to realistic counts ----
const NAMED: Vehicle[] = [
  v('FRA-0142', 'Toyota RAV4', 2025, 'suv', 'F-RM 214', 'available', 'Lot B · Bay 14', 12408, '/cars/rav4.jpg'),
  v('FRA-0087', 'Tesla Model 3', 2024, 'midsize', 'F-TE 551', 'on_rent', 'One-way to MUC · due Oct 20', 21930, '/cars/model3.jpg', true),
  v('FRA-0203', 'BMW 5 Series', 2025, 'premium', 'F-MB 87', 'available', 'Lot A · Bay 3', 6215, '/cars/bmw5.jpg'),
  v('FRA-0019', 'Toyota Sienna', 2023, 'minivan', 'F-ZL 730', 'maintenance', 'Brake pads · ready Oct 17', 41870, '/cars/sienna.jpg'),
  v('FRA-0156', 'Volkswagen Golf', 2024, 'compact', 'F-DG 412', 'available', 'Lot B · Bay 2', 17302, '/cars/golf.jpg'),
  v('FRA-0171', 'Kia EV6', 2025, 'suv', 'F-HX 620', 'on_rent', 'Due back Oct 18 · FRA', 9544, '/cars/ev6.jpg', true),
  v('FRA-0064', 'Ford Mustang', 2024, 'convertible', 'F-PQ 193', 'reserved', 'Pick-up today · 14:30', 14120, '/cars/mustang.jpg'),
  v('FRA-0033', 'Jeep Wrangler', 2023, 'suv', 'F-CJ 448', 'maintenance', 'Windshield chip · part on order', 33066, '/cars/wrangler.jpg'),
  v('FRA-0098', 'Toyota RAV4', 2024, 'suv', 'F-KX 97', 'on_rent', 'Due back Oct 17 · FRA', 27751, '/cars/rav4.jpg'),
  v('FRA-0012', 'Volkswagen Golf', 2021, 'compact', 'F-GR 355', 'retired', 'Sold Sep 30', 88410, '/cars/golf.jpg'),
]

function v(unit: string, model: string, year: number, classId: ClassId, plate: string, status: VehicleStatus, note: string, odometer: number, imageUrl: string, electric = false): Vehicle {
  const className = CLASSES.find((c) => c.id === classId)!.name
  return { unit, model, year, classId, className, plate, status, note, odometer, imageUrl, electric }
}

const TARGET: Record<VehicleStatus, number> = { available: 38, reserved: 12, on_rent: 61, maintenance: 7, retired: 2 }
db.fleet = [...NAMED]
let n = 300
for (const [status, count] of Object.entries(TARGET) as [VehicleStatus, number][]) {
  let have = db.fleet.filter((x) => x.status === status).length
  while (have < count) {
    const c = CLASSES[n % CLASSES.length]
    const note = { available: `Lot ${'ABC'[n % 3]} · Bay ${(n % 30) + 1}`, reserved: `Pick-up Oct ${16 + (n % 3)}`, on_rent: `Due back Oct ${17 + (n % 5)}`, maintenance: 'Service A', retired: 'Sold' }[status]
    db.fleet.push(v(`FRA-0${n}`, c.model, 2023 + (n % 3), c.id, `F-${String.fromCharCode(65 + (n % 26))}${String.fromCharCode(65 + ((n * 7) % 26))} ${100 + (n % 900)}`, status, note, 5000 + ((n * 977) % 40000), c.image, c.power === 'electric'))
    have++
    n++
  }
}

// A small Munich branch so the branch switcher has something to show.
db.fleet.push(
  v('MUC-0011', 'BMW 5 Series', 2025, 'premium', 'M-RB 311', 'available', 'P2 · Bay 4', 8120, '/cars/bmw5.jpg'),
  v('MUC-0024', 'Volkswagen Golf', 2024, 'compact', 'M-GK 724', 'available', 'P2 · Bay 9', 15402, '/cars/golf.jpg'),
  v('MUC-0031', 'Tesla Model 3', 2025, 'midsize', 'M-TE 31', 'reserved', 'Pick-up Oct 17 · 08:00', 4310, '/cars/model3.jpg', true),
  v('MUC-0047', 'Toyota RAV4', 2024, 'suv', 'M-RV 47', 'on_rent', 'Due back Oct 19 · MUC', 22870, '/cars/rav4.jpg'),
  v('MUC-0052', 'Jeep Wrangler', 2023, 'suv', 'M-JW 52', 'maintenance', 'Tyre change · ready today', 30114, '/cars/wrangler.jpg'),
)

db.customers = [
  cust('c1', 'Jordan Reyes', 'gold', ['pass', 'DE · to 2029'], ['pass', '35'], ['pass', 'Clear'], ['pass', 'Visa 4417'], 'eligible'),
  cust('c2', 'Priya Natarajan', 'silver', ['pass', 'NL · to 2028'], ['pass', '41'], ['pass', 'Clear'], ['pass', 'Amex 1009'], 'eligible'),
  cust('c3', 'Marcus Webb', 'blue', ['pass', 'FR · to 2030'], ['warn', '23 · +€25/day'], ['pass', 'Clear'], ['pass', 'Visa 8812'], 'eligible'),
  {
    ...cust('c4', 'Dana Whitfield', 'blue', ['pass', 'DE · to 2027'], ['pass', '38'], ['fail', 'Blocked'], ['fail', 'Declined ×2'], 'blocked'),
    blockReason: '€1,240 in damage on RM-39021 is still unpaid. Bookings are refused until it’s settled or a manager lifts the block.',
    audit: [
      { at: 'Oct 3 · 09:12', by: 'System', text: 'Card declined twice at FRA counter' },
      { at: 'Jun 18 · 14:40', by: 'Ana K., FRA', text: 'Blocked: unpaid damage €1,240 on RM-39021' },
      { at: 'Jun 2 · 11:05', by: 'Claims team', text: 'Damage claim sent, no reply after 2 reminders' },
    ],
  },
  cust('c5', 'Luis Ortega', 'gold', ['warn', 'Expires mid-trip'], ['pass', '29'], ['pass', 'Clear'], ['pass', 'MC 3321'], 'review'),
  cust('c6', 'Tomasz Nowak', 'blue', ['warn', 'USA · needs IDP'], ['pass', '33'], ['pass', 'Clear'], ['pass', 'Visa 0457'], 'review'),
  cust('c7', 'Hannah Kim', 'silver', ['pass', 'DE · to 2031'], ['pass', '27'], ['pass', 'Clear'], ['pass', 'Visa 2290'], 'eligible'),
]

function cust(id: string, name: string, tier: Customer['tier'], license: [Customer['checks']['age']['status'], string], age: [Customer['checks']['age']['status'], string], history: [Customer['checks']['age']['status'], string], payment: [Customer['checks']['age']['status'], string], result: Customer['result']): Customer {
  const c = (x: [Customer['checks']['age']['status'], string]) => ({ status: x[0], label: x[1] })
  return { id, name, tier, since: '2023', rentals: 3 + (id.charCodeAt(1) % 9), checks: { license: c(license), age: c(age), history: c(history), payment: c(payment) }, result, audit: [] }
}

// Staff bookings at FRA. Times are relative to the server's "today" so the board always looks live;
// RM-48213 is the canonical example booking (Oct 16–20, €539.40) and keeps fixed dates.
const D = today()
const at = (days: number, hm: string) => `${addDays(D, days)}T${hm}`
db.staffBookings = [
  { ref: 'RM-48213', customer: 'Jordan Reyes', vehicle: 'Toyota RAV4 · FRA-0142', unit: 'FRA-0142', when: 'Pick-up Oct 16 · 10:00 → MUC Oct 20', stage: 'reserved', addonIds: ['gps'], protectionId: 'full', total: 539.4, pickup: 'FRA', dropoff: 'MUC', from: '2026-10-16T10:00', to: '2026-10-20T10:00', returnedAt: null },
  { ref: 'RM-48190', customer: 'Priya Natarajan', vehicle: 'Ford Mustang · FRA-0064', unit: 'FRA-0064', when: 'Pick-up today 14:30 → FRA', stage: 'reserved', addonIds: [], protectionId: 'full', total: 412.08, pickup: 'FRA', dropoff: 'FRA', from: at(0, '14:30'), to: at(3, '14:30'), returnedAt: null },
  { ref: 'RM-48102', customer: 'Hannah Kim', vehicle: 'Kia EV6 · FRA-0171', unit: 'FRA-0171', when: 'Due back in 2 days · 12:00', stage: 'on_road', addonIds: ['extra_driver'], protectionId: 'standard', total: 468.9, pickup: 'FRA', dropoff: 'FRA', from: at(-2, '12:00'), to: at(2, '12:00'), returnedAt: null },
  { ref: 'RM-48077', customer: 'Marcus Webb', vehicle: 'Toyota RAV4 · FRA-0098', unit: 'FRA-0098', when: 'Due back today · 09:00', stage: 'on_road', addonIds: ['child_seat', 'gps'], protectionId: 'basic', total: 522.14, pickup: 'FRA', dropoff: 'FRA', from: at(-4, '09:00'), to: at(0, '09:00'), returnedAt: null },
  { ref: 'RM-48011', customer: 'Luis Ortega', vehicle: 'BMW 5 Series · FRA-0203', unit: 'FRA-0203', when: 'Returned 08:40 · 10 min early', stage: 'returned', addonIds: [], protectionId: 'basic', total: 701.33, pickup: 'FRA', dropoff: 'FRA', from: at(-5, '08:50'), to: at(0, '08:50'), returnedAt: at(0, '08:40') },
  { ref: 'RM-47994', customer: 'Tomasz Nowak', vehicle: 'Volkswagen Golf · FRA-0156', unit: 'FRA-0156', when: 'Returned 09:55 · on time', stage: 'returned', addonIds: ['gps'], protectionId: 'basic', total: 236.7, pickup: 'FRA', dropoff: 'FRA', from: at(-3, '10:00'), to: at(0, '10:00'), returnedAt: at(0, '09:55') },
  { ref: 'RM-47730', customer: 'Priya Natarajan', vehicle: 'Toyota Sienna · FRA-0019', unit: 'FRA-0019', when: 'Closed · damage ticket R-2291', stage: 'closed', addonIds: [], protectionId: 'full', total: 598.12, pickup: 'FRA', dropoff: 'FRA', from: at(-7, '10:00'), to: at(-2, '10:00'), returnedAt: at(-2, '16:05') },
]
