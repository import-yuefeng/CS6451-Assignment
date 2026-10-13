import { keepPreviousData, useQuery } from '@tanstack/react-query'
import * as api from './endpoints'
import type { QuoteRequest, TripQuery } from './types'

export const qk = {
  locations: ['locations'] as const,
  availability: (t: TripQuery) => ['availability', t] as const,
  catalog: ['catalog'] as const,
  quote: (q: QuoteRequest) => ['quote', q] as const,
  booking: (ref: string) => ['booking', ref] as const,
  fleet: ['staff', 'fleet'] as const,
  vehicle: (unit: string) => ['staff', 'vehicle', unit] as const,
  customers: ['staff', 'customers'] as const,
  plugins: ['staff', 'plugins'] as const,
  seasons: ['staff', 'seasons'] as const,
  staffBookings: ['staff', 'bookings'] as const,
}

export const useLocations = () => useQuery({ queryKey: qk.locations, queryFn: api.getLocations, staleTime: Infinity })
export const useCatalog = () => useQuery({ queryKey: qk.catalog, queryFn: api.getCatalog, staleTime: Infinity })
export const useAvailability = (t: TripQuery) => useQuery({ queryKey: qk.availability(t), queryFn: () => api.getAvailability(t) })

// The price always comes from the backend. Keep showing the previous quote while a new one loads,
// so the breakdown animates from old numbers to new ones instead of flashing empty.
export const useQuote = (q: QuoteRequest | null) =>
  useQuery({
    queryKey: q ? qk.quote(q) : ['quote', 'none'],
    queryFn: () => api.createQuote(q!),
    enabled: !!q,
    placeholderData: keepPreviousData,
    staleTime: 60_000,
  })

export const useBooking = (ref: string) => useQuery({ queryKey: qk.booking(ref), queryFn: () => api.getBooking(ref) })
