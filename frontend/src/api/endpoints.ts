import { api, apiForm } from './client'
import type {
  AvailabilityResponse, Booking, BookingStage, Catalog, ChangeStatusRequest, CreateBookingRequest, CreateVehicleRequest, Customer,
  CustomersResponse, Driver, EligibilityResponse, FleetResponse, InspectionRequest, InspectionResult, LicenseUploadResponse, Location,
  LoginRequest, LoginResponse, Me, PricingPlugin, Quote, QuoteRequest, SeasonBand, SimulateRequest, StaffBookingDetail,
  StaffBookingsResponse, StaffMe, TripQuery, UpdateBookingRequest, Vehicle, VehicleDetail, VehicleStatus, VinDecodeResponse,
} from './types'

// ---- auth ----
export const login = (body: LoginRequest) => api<LoginResponse>('POST', '/auth/login', body)
export const logout = () => api<void>('POST', '/auth/logout')
export const getMe = () => api<Me>('GET', '/me')
export const getStaffMe = () => api<StaffMe>('GET', '/staff/me')

// ---- customer ----
export const getLocations = () => api<Location[]>('GET', '/locations')
export const getAvailability = (t: TripQuery) =>
  api<AvailabilityResponse>('GET', '/availability', undefined, { ...t })
export const getCatalog = () => api<Catalog>('GET', '/catalog')
export const createQuote = (q: QuoteRequest) => api<Quote>('POST', '/quotes', q)
export const checkEligibility = (driver: Driver, trip: TripQuery) =>
  api<EligibilityResponse>('POST', '/eligibility', { driver, trip })
export const uploadLicense = (file: File, licenseNumber: string) => {
  const form = new FormData()
  form.append('file', file)
  form.append('licenseNumber', licenseNumber)
  return apiForm<LicenseUploadResponse>('POST', '/licenses', form)
}
export const createBooking = (b: CreateBookingRequest) => api<Booking>('POST', '/bookings', b)
export const getBooking = (ref: string) => api<Booking>('GET', `/bookings/${ref}`)
export const updateBooking = (ref: string, patch: UpdateBookingRequest) => api<Booking>('PATCH', `/bookings/${ref}`, patch)
export const cancelBooking = (ref: string) => api<Booking>('POST', `/bookings/${ref}/cancel`)

// ---- staff: fleet ----
export const getFleet = (q: { location: string; status?: VehicleStatus; classId?: string; search?: string; limit?: number; cursor?: string | null }) =>
  api<FleetResponse>('GET', '/staff/fleet', undefined, q)
export const getVehicle = (unit: string) => api<VehicleDetail>('GET', `/staff/fleet/${unit}`)
export const changeVehicleStatus = (unit: string, body: ChangeStatusRequest) =>
  api<Vehicle>('PATCH', `/staff/fleet/${unit}/status`, body)
export const decodeVin = (vin: string) => api<VinDecodeResponse>('GET', `/staff/vin/${vin}`)
export const createVehicle = (body: CreateVehicleRequest & { location: string }) => api<Vehicle>('POST', '/staff/fleet', body)

// ---- staff: customers ----
export const getCustomers = (q: { search?: string; limit?: number; cursor?: string | null }) =>
  api<CustomersResponse>('GET', '/staff/customers', undefined, q)
export const liftBlock = (id: string, note: string) => api<Customer>('POST', `/staff/customers/${id}/unblock`, { note })

// ---- staff: pricing ----
export const getPlugins = () => api<PricingPlugin[]>('GET', '/staff/pricing/plugins')
export const savePlugins = (plugins: Pick<PricingPlugin, 'id' | 'enabled'>[]) =>
  api<PricingPlugin[]>('PUT', '/staff/pricing/plugins', { plugins })
export const getSeasons = () => api<SeasonBand[]>('GET', '/staff/pricing/plugins/season/bands')
export const saveSeasons = (bands: SeasonBand[]) => api<SeasonBand[]>('PUT', '/staff/pricing/plugins/season/bands', { bands })
export const simulatePrice = (body: SimulateRequest) => api<Quote>('POST', '/staff/pricing/simulate', body)

// ---- staff: bookings ----
export const getStaffBookings = (location: string, stage?: BookingStage) =>
  api<StaffBookingsResponse>('GET', '/staff/bookings', undefined, { location, stage })
export const getStaffBooking = (ref: string) => api<StaffBookingDetail>('GET', `/staff/bookings/${ref}`)
export const inspectReturn = (ref: string, body: InspectionRequest) =>
  api<InspectionResult>('POST', `/staff/bookings/${ref}/inspection`, body)
export const checkoutBooking = (ref: string) => api<{ ref: string; stage: BookingStage }>('POST', `/staff/bookings/${ref}/checkout`)
export const closeBooking = (ref: string, body: InspectionRequest) => api<Booking>('POST', `/staff/bookings/${ref}/close`, body)
