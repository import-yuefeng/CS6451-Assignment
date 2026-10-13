import { createContext, useContext, useEffect, useReducer, type ReactNode } from 'react'
import type { Addon, ClassId, Driver, Protection, TripQuery } from '../api/types'

// The customer's in-progress booking. Kept in sessionStorage so a refresh doesn't lose it.
export interface Draft {
  trip: TripQuery
  classId?: ClassId
  protectionId: Protection['id']
  addonIds: Addon['id'][]
  driver: Driver
  quoteId?: string
}

// Tomorrow 10:00 → four days later, in the browser's local time.
function defaultTrip(): TripQuery {
  const pad = (n: number) => String(n).padStart(2, '0')
  const day = (offset: number) => {
    const d = new Date()
    d.setDate(d.getDate() + offset)
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T10:00`
  }
  return { pickup: 'FRA', dropoff: 'MUC', from: day(1), to: day(5), driverAge: 30 }
}

export const EMPTY_DRIVER: Driver = { firstName: '', lastName: '', dateOfBirth: '', phone: '', licenseNumber: '', licenseRegion: '', licenseExpiry: '' }

const INITIAL: Draft = {
  trip: defaultTrip(),
  protectionId: 'full',
  addonIds: ['gps'],
  driver: EMPTY_DRIVER, // filled from GET /me once the customer signs in
}

type Action =
  | { type: 'trip'; trip: TripQuery }
  | { type: 'class'; classId: ClassId }
  | { type: 'protection'; id: Protection['id'] }
  | { type: 'toggleAddon'; id: Addon['id'] }
  | { type: 'driver'; driver: Partial<Driver> }
  | { type: 'quote'; quoteId: string }
  | { type: 'reset' }

function reducer(s: Draft, a: Action): Draft {
  switch (a.type) {
    case 'trip': return { ...s, trip: a.trip }
    case 'class': return { ...s, classId: a.classId }
    case 'protection': return { ...s, protectionId: a.id }
    case 'toggleAddon': return { ...s, addonIds: s.addonIds.includes(a.id) ? s.addonIds.filter((x) => x !== a.id) : [...s.addonIds, a.id] }
    case 'driver': return { ...s, driver: { ...s.driver, ...a.driver } }
    case 'quote': return { ...s, quoteId: a.quoteId }
    case 'reset': return { ...INITIAL, trip: defaultTrip() }
  }
}

const KEY = 'roam.draft.v3'
const Ctx = createContext<[Draft, React.Dispatch<Action>] | null>(null)

export function DraftProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(reducer, INITIAL, (init) => {
    try {
      const raw = sessionStorage.getItem(KEY)
      return raw ? { ...init, ...(JSON.parse(raw) as Draft) } : init
    } catch {
      return init
    }
  })
  useEffect(() => {
    try {
      sessionStorage.setItem(KEY, JSON.stringify(state))
    } catch {
      /* storage unavailable */
    }
  }, [state])
  return <Ctx.Provider value={[state, dispatch]}>{children}</Ctx.Provider>
}

export function useDraft() {
  const v = useContext(Ctx)
  if (!v) throw new Error('useDraft outside DraftProvider')
  return v
}
