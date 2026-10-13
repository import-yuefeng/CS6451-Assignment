// Mock pricing engine: runs the enabled plug-ins in their configured order.
// The real engine lives in the backend; this only mirrors its contract so the UI can be built.
import type { ClassId, LoyaltyTier, Quote, QuoteLine, QuoteRequest } from '../api/types'
import { ADDONS, CLASSES, LOCATIONS, ONE_WAY, PROTECTIONS, TAX, db } from './data'
import { localIso } from './clock'
import { sessionTier } from './session'

const r2 = (x: number) => Math.round(x * 100) / 100
const eur = (x: number) => `€${x.toFixed(2).replace(/\.00$/, '')}`
const pct = (m: number) => `${Math.round(Math.abs(1 - m) * 100)}%`

export function days(from: string, to: string) {
  return Math.max(1, Math.ceil((Date.parse(to) - Date.parse(from)) / 86_400_000))
}

export function driverAge(dob: string, at: string) {
  const b = new Date(dob), d = new Date(at)
  let a = d.getFullYear() - b.getFullYear()
  if (d.getMonth() < b.getMonth() || (d.getMonth() === b.getMonth() && d.getDate() < b.getDate())) a--
  return a
}

function seasonFor(dateIso: string) {
  const md = dateIso.slice(5, 10)
  return db.seasons.find((s) => (s.start <= s.end ? md >= s.start && md <= s.end : md >= s.start || md <= s.end))
}

const TIER_MULT: Record<LoyaltyTier, number> = { blue: 1, silver: 0.95, gold: 0.9 }
const TIER_NAME: Record<LoyaltyTier, string> = { blue: 'Blue', silver: 'Silver', gold: 'Gold' }

export function quote(req: QuoteRequest, tier: LoyaltyTier = sessionTier()): Quote {
  const cls = CLASSES.find((c) => c.id === req.classId)!
  const n = days(req.trip.from, req.trip.to)
  const lines: QuoteLine[] = []
  let total = 0
  const push = (l: Omit<QuoteLine, 'runningTotal'>) => {
    total = r2(total + l.amount)
    lines.push({ ...l, runningTotal: total })
  }
  const mult = (pluginId: string, m: number, label: string) => {
    const next = r2(total * m)
    push({ pluginId, label, amount: r2(next - total), kind: 'multiplier', detail: `×${m.toFixed(2)}` })
  }

  for (const p of db.plugins.filter((x) => x.enabled)) {
    switch (p.id) {
      case 'base':
        push({ pluginId: 'base', label: `${cls.name} for ${n} day${n > 1 ? 's' : ''}`, detail: `${eur(cls.base)} a day`, amount: cls.base * n, kind: 'base' })
        break
      case 'season': {
        const s = seasonFor(req.trip.from)
        if (s && s.multiplier !== 1)
          mult('season', s.multiplier, s.multiplier > 1 ? `${s.name} season, prices are ${pct(s.multiplier)} higher` : `${s.name} season, prices are ${pct(s.multiplier)} lower`)
        break
      }
      case 'length':
        if (n >= 7) mult('length', 0.85, 'Trips of 7+ days get 15% off')
        else if (n >= 3) mult('length', 0.95, 'Trips of 3–6 days get 5% off')
        break
      case 'loyalty':
        if (TIER_MULT[tier] !== 1) mult('loyalty', TIER_MULT[tier], `You’re ${TIER_NAME[tier]}, so you save ${pct(TIER_MULT[tier])}`)
        break
      case 'young':
        if (req.trip.driverAge < 25) push({ pluginId: 'young', label: 'Young driver fee', detail: `€25 a day · age ${req.trip.driverAge}`, amount: 25 * n, kind: 'fee' })
        else push({ pluginId: 'young', label: 'Young driver fee', detail: `Skipped · age ${req.trip.driverAge}`, amount: 0, kind: 'skipped' })
        break
      case 'oneway':
        if (req.trip.pickup !== req.trip.dropoff) {
          const city = LOCATIONS.find((l) => l.code === req.trip.dropoff)?.city ?? req.trip.dropoff
          push({ pluginId: 'oneway', label: `Dropping off in ${city}`, detail: 'One-way fee', amount: ONE_WAY[`${req.trip.pickup}>${req.trip.dropoff}`] ?? 150, kind: 'fee' })
        }
        break
      case 'addons':
        for (const id of req.addonIds) {
          const a = ADDONS.find((x) => x.id === id)!
          push({ pluginId: 'addons', label: a.name, detail: `${eur(a.perDay)} a day`, amount: a.perDay * n, kind: 'addon' })
        }
        {
          const pr = PROTECTIONS.find((x) => x.id === req.protectionId)!
          if (pr.perDay) push({ pluginId: 'addons', label: `${pr.name} protection`, detail: `${eur(pr.perDay)} a day`, amount: pr.perDay * n, kind: 'addon' })
        }
        break
      case 'tax': {
        const rate = TAX[req.trip.pickup] ?? 0.1
        push({ pluginId: 'tax', label: 'Taxes and airport fees', detail: `${+(rate * 100).toFixed(2)}%`, amount: r2(total * rate), kind: 'tax' })
        break
      }
      case 'flash':
        mult('flash', 0.85, 'Weekend flash sale, 15% off')
        break
    }
  }

  const local = localIso(new Date(Date.parse(req.trip.from) - 86_400_000))
  const q: Quote = {
    quoteId: `Q-${Math.random().toString(36).slice(2, 8).toUpperCase()}`,
    currency: 'EUR',
    lines,
    total,
    dueNow: 0,
    cardHold: 300,
    freeCancelUntil: local,
  }
  db.quotes.set(q.quoteId, q)
  return q
}

// Per-day price after multipliers only, shown on results cards.
export function perDay(classId: ClassId, trip: QuoteRequest['trip']) {
  const q = quote({ trip, classId, protectionId: 'basic', addonIds: [] })
  const rental = q.lines.filter((l) => l.kind === 'base' || l.kind === 'multiplier').reduce((s, l) => s + l.amount, 0)
  const n = days(trip.from, trip.to)
  return { perDay: r2(rental / n), rentalTotal: r2(rental) }
}
