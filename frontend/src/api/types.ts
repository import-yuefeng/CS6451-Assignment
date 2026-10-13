// REST contract shared with the backend team. docs/openapi.yaml is the source of truth;
// keep this file in sync with it. All money is EUR (euros) as a number with 2 decimals;
// responses that carry prices also carry `currency: 'EUR'` so the UI never assumes.

export type ClassId = 'compact' | 'midsize' | 'suv' | 'premium' | 'minivan' | 'convertible'
export type Power = 'gas' | 'hybrid' | 'electric'
export type LoyaltyTier = 'blue' | 'silver' | 'gold'

// ---- auth & current user ----

export type Role = 'customer' | 'staff' | 'manager'

export interface LoginRequest {
  email: string
  password: string
}

export interface LoginResponse {
  role: Role
}

/** GET /me — the signed-in customer. */
export interface Me {
  id: string
  firstName: string
  lastName: string
  email: string
  tier: LoyaltyTier
  driver: Driver // saved driver profile, used to prefill the driver step
  cards: { brand: string; last4: string }[]
}

/** GET /staff/me — the signed-in staff member and the branches they can work in. */
export interface StaffMe {
  id: string
  name: string
  initials: string
  role: Exclude<Role, 'customer'>
  branches: Location[]
  defaultBranch: string
}

export interface LicenseUploadResponse {
  status: 'verified' | 'pending_review'
  licenseNumber: string
  licenseRegion: string
  licenseExpiry: string // YYYY-MM
}

export interface Location {
  code: string
  name: string
  city: string
}

export interface TripQuery {
  pickup: string // location code, e.g. "FRA"
  dropoff: string
  from: string // ISO 8601 local datetime, "2026-10-16T10:00"
  to: string
  driverAge: number
}

export interface VehicleClass {
  id: ClassId
  name: string
  exampleModel: string
  imageUrl: string
  seats: number
  bags: number
  transmission: string
  power: Power
  efficiency: string
  available: number
  perDay: number // after season, length and loyalty
  rentalTotal: number // perDay × days, before fees and tax
  oneWayFee: number
  badge?: { kind: 'best' | 'scarce'; label: string }
}

export interface AvailabilityResponse {
  currency: Currency
  trip: TripQuery
  days: number
  classes: VehicleClass[]
  facets: { power: Record<Power, number>; pickupPoint: { id: string; label: string; count: number }[] }
}

export interface Protection {
  id: 'basic' | 'standard' | 'full'
  name: string
  description: string
  perDay: number
}

export interface Addon {
  id: 'gps' | 'child_seat' | 'extra_driver'
  name: string
  description: string
  perDay: number
}

export interface Catalog {
  protections: Protection[]
  addons: Addon[]
  policies: Policy[]
}

export interface QuoteRequest {
  trip: TripQuery
  classId: ClassId
  protectionId: Protection['id']
  addonIds: Addon['id'][]
}

export type QuoteLineKind = 'base' | 'multiplier' | 'fee' | 'addon' | 'tax' | 'skipped'

export interface QuoteLine {
  pluginId: string
  label: string // customer-facing, plain language
  detail?: string
  amount: number // signed delta; 0 for skipped
  runningTotal: number
  kind: QuoteLineKind
}

export type Currency = 'EUR'

export interface Quote {
  quoteId: string
  currency: Currency
  lines: QuoteLine[]
  total: number
  dueNow: number
  cardHold: number
  freeCancelUntil: string
}

export interface Driver {
  firstName: string
  lastName: string
  dateOfBirth: string // YYYY-MM-DD
  phone: string
  licenseNumber: string
  licenseRegion: string
  licenseExpiry: string // YYYY-MM
}

export type CheckStatus = 'pass' | 'warn' | 'fail'

export interface EligibilityFix {
  id: 'upload_license' | 'change_driver' | 'call'
  label: string
  description: string
  cta: string
}

export interface EligibilityCheck {
  id: 'age' | 'license' | 'history' | 'payment'
  title: string
  status: CheckStatus
  detail: string
}

export interface EligibilityResponse {
  eligible: boolean
  checks: EligibilityCheck[]
  heldUntil?: string
  fixes?: EligibilityFix[]
  headline?: string
  explanation?: string
}

export type BookingStatus = 'reserved' | 'picked_up' | 'returned' | 'closed' | 'cancelled'

export interface TimelineStep {
  id: 'reserved' | 'picked_up' | 'on_road' | 'returned' | 'closed'
  label: string
  detail: string
  state: 'done' | 'current' | 'todo'
}

export interface Policy {
  id: string
  title: string
  body: string
}

export interface Booking {
  ref: string
  status: BookingStatus
  trip: TripQuery & { pickupName: string; dropoffName: string; pickupCity: string; dropoffCity: string }
  vehicleClass: VehicleClass
  unit?: string
  driver: Driver
  protectionId: Protection['id']
  addonIds: Addon['id'][]
  quote: Quote
  timeline: TimelineStep[]
  policies: Policy[]
  pickupPoint: string
  daysUntilPickup: number // computed by the server from its own clock
}

export interface CreateBookingRequest extends QuoteRequest {
  quoteId: string
  driver: Driver
  acceptedTerms: boolean
}

export interface UpdateBookingRequest {
  protectionId?: Protection['id']
  addonIds?: Addon['id'][]
  to?: string
}

// ---- staff ----

export type VehicleStatus = 'available' | 'reserved' | 'on_rent' | 'maintenance' | 'retired'

export interface Vehicle {
  unit: string
  model: string
  year: number
  classId: ClassId
  className: string
  plate: string
  status: VehicleStatus
  note: string
  odometer: number
  imageUrl: string
  electric: boolean
}

export interface Page {
  nextCursor: string | null // pass back as ?cursor= for the next page; null on the last page
  total: number // items matching the filters, across all pages
}

export interface FleetResponse extends Page {
  location: Location
  counts: Record<VehicleStatus, number> // whole branch, ignores filters
  vehicles: Vehicle[]
}

export interface CustomersResponse extends Page {
  customers: Customer[]
}

export interface RepairStep {
  label: string
  detail: string
  state: 'done' | 'current' | 'todo'
}

export interface VehicleDetail extends Vehicle {
  vin: string
  homeSpot: string
  nextService: string
  repair?: { id: string; readyBy: string; steps: RepairStep[]; note: string }
  history: { date: string; title: string; detail: string }[]
}

export interface ChangeStatusRequest {
  status: VehicleStatus
  reason?: string
}

export interface VinDecodeResponse {
  vin: string
  model: string
  year: number
  suggestedClassId: ClassId
  seats: number
  bags: number
  imageUrl: string
}

export interface CreateVehicleRequest {
  vin: string
  classId: ClassId
  plate: string
  homeSpot: string
  odometer: number
  availableImmediately: boolean
}

export interface CustomerCheck {
  status: CheckStatus
  label: string
}

export interface Customer {
  id: string
  name: string
  tier: LoyaltyTier
  since: string
  rentals: number
  checks: { license: CustomerCheck; age: CustomerCheck; history: CustomerCheck; payment: CustomerCheck }
  result: 'eligible' | 'review' | 'blocked'
  blockReason?: string
  audit: { at: string; by: string; text: string }[]
}

export type PluginKind = 'base' | 'multiplier' | 'per_day' | 'fee' | 'tax'

export interface PricingPlugin {
  id: string
  name: string
  kind: PluginKind
  summary: string
  enabled: boolean
  draft: boolean
}

export interface SeasonBand {
  id: string
  name: string
  start: string // MM-DD
  end: string // MM-DD
  multiplier: number
}

export interface SimulateRequest extends QuoteRequest {
  tier: LoyaltyTier
}

export type BookingStage = 'reserved' | 'on_road' | 'returned' | 'closed'

export interface StaffBooking {
  ref: string
  customer: string
  vehicle: string
  when: string
  stage: BookingStage
  addonIds: Addon['id'][]
  protectionId: Protection['id']
  total: number
}

/** GET /staff/bookings/{ref} */
export interface StaffBookingDetail extends StaffBooking {
  unit: string
  pickup: string
  dropoff: string
  from: string
  to: string // booked return time; late fees count from here
  returnedAt: string | null // set once the car is back
  now: string // server clock, local time at the branch
}

export interface StaffBookingsResponse {
  location: Location
  date: string // server's "today" at the branch, YYYY-MM-DD
  counts: Record<'pickups' | 'on_road' | 'returns_due' | 'to_inspect' | 'closed_week', number>
  bookings: StaffBooking[]
}

export interface InspectionRequest {
  returnedAt: string
  fuelEighths: number
  odometer: number
  zones: { zone: string; ok: boolean }[]
}

export interface InspectionResult {
  lines: { label: string; detail: string; amount: number }[]
  newTotal: number
  chargeNow: number
}

export interface ApiErrorBody {
  error: {
    code: string
    message: string
    fields?: Record<string, string>
    quote?: Quote // only with code "price_changed": the price the customer would pay now
  }
}
