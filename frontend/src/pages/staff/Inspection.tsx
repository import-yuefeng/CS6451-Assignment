import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Check, ChevronRight, TriangleAlert } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { closeBooking, getStaffBooking, getVehicle, inspectReturn } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { InspectionRequest, InspectionResult } from '../../api/types'
import { useToast } from '../../components/toast'
import { AnimatedMoney, Button, Notice, Skeleton, Tag } from '../../components/ui'
import { eur, signed } from '../../lib/format'
import { spring, springFast } from '../../lib/motion'

const ZONES = ['Front', 'Driver side', 'Rear', 'Passenger side', 'Glass and tires', 'Interior']

export default function InspectionPage() {
  const { ref = '' } = useParams()
  const nav = useNavigate()
  const qc = useQueryClient()
  const toast = useToast()
  const detail = useQuery({ queryKey: ['staff', 'booking', ref], queryFn: () => getStaffBooking(ref) })
  const b = detail.data
  const vehicle = useQuery({ queryKey: qk.vehicle(b?.unit ?? ''), queryFn: () => getVehicle(b!.unit), enabled: !!b })

  // Defaults come from the server: when the car actually came back (or "now"), and the last odometer reading.
  const [returnedEdit, setReturnedAt] = useState<string | null>(null)
  const returnedAt = returnedEdit ?? b?.returnedAt ?? b?.now ?? ''
  const [fuel, setFuel] = useState(8)
  const [odoEdit, setOdo] = useState<string | null>(null)
  const odo = odoEdit ?? (vehicle.data ? String(vehicle.data.odometer) : '')
  const [zones, setZones] = useState<Record<string, boolean>>(Object.fromEntries(ZONES.map((z) => [z, true])))
  const [bill, setBill] = useState<InspectionResult>()
  const [busy, setBusy] = useState(false)

  // Every change asks the server for the new bill, so staff see the charge before they commit.
  const body: InspectionRequest = { returnedAt, fuelEighths: fuel, odometer: Number(odo) || 0, zones: ZONES.map((z) => ({ zone: z, ok: zones[z] })) }
  const bodyKey = JSON.stringify(body)
  useEffect(() => {
    if (!returnedAt) return
    let live = true
    setBusy(true)
    const t = window.setTimeout(() => {
      inspectReturn(ref, JSON.parse(bodyKey) as InspectionRequest)
        .then((r) => live && setBill(r))
        .finally(() => live && setBusy(false))
    }, 200)
    return () => { live = false; window.clearTimeout(t) }
  }, [ref, bodyKey, returnedAt])

  const close = useMutation({
    // The server re-prices from the same inspection data; the preview above is never trusted.
    mutationFn: () => closeBooking(ref, body),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: qk.staffBookings })
      toast(`${ref} closed${bill?.chargeNow ? ` and ${eur(bill.chargeNow)} charged` : ''}. Card hold released.`)
      nav('/staff/bookings')
    },
  })

  const base = bill ? bill.newTotal - bill.chargeNow : undefined
  const late = b && returnedAt ? Math.round((Date.parse(returnedAt) - Date.parse(b.to)) / 60000) : 0

  return (
    <div className="page stack gap-20" style={{ paddingTop: 8 }}>
      <nav className="row gap-8" style={{ fontSize: 14, fontWeight: 600 }} aria-label="Breadcrumb">
        <Link to="/staff/bookings" style={{ textDecoration: 'none' }}>Bookings</Link>
        <ChevronRight size={14} color="var(--ink-3)" />
        <span className="ink2">{ref}</span>
      </nav>
      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <h1 className="h1">Return inspection</h1>
          <p className="lede">{b ? `${b.customer} · ${b.vehicle} · due back ${new Date(b.to).toLocaleString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })}` : <Skeleton w={320} />}</p>
        </div>
        {b && <Tag tone={b.stage === 'returned' ? 'gold' : b.stage === 'closed' ? 'green' : 'neutral'}>{b.stage === 'returned' ? 'Returned · to inspect' : b.stage === 'on_road' ? 'Checking in' : b.stage === 'closed' ? 'Closed' : 'Reserved'}</Tag>}
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) 420px', gap: 20, alignItems: 'start' }}>
        <div className="stack gap-20">
          <div className="grid-3">
            <div className="card" style={{ padding: 20 }}>
              <label className="cap" htmlFor="ret">Returned</label>
              <input id="ret" type="datetime-local" value={returnedAt} onChange={(e) => setReturnedAt(e.target.value)} style={{ display: 'block', marginTop: 8, border: 0, background: 'transparent', fontFamily: 'var(--display)', fontSize: 20, fontWeight: 800, width: '100%' }} />
              <AnimatePresence mode="wait" initial={false}>
                <motion.div key={late > 29 ? 'late' : 'ok'} initial={{ opacity: 0, y: 4 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -4 }} transition={springFast} style={{ fontSize: 13, fontWeight: 600, color: late > 29 ? 'var(--danger)' : 'var(--accent)' }}>
                  {late > 29 ? `${Math.floor(late / 60)} h ${late % 60} min after ${b!.to.slice(11, 16)}` : late > 0 ? 'Inside the 29-min grace' : 'On time'}
                </motion.div>
              </AnimatePresence>
            </div>
            <div className="card" style={{ padding: 20 }}>
              <div className="cap">Fuel</div>
              <div className="row gap-4" style={{ marginTop: 14 }} role="radiogroup" aria-label="Fuel level in eighths">
                {Array.from({ length: 8 }, (_, i) => (
                  <motion.button key={i} role="radio" aria-checked={fuel === i + 1} aria-label={`${i + 1}/8`} onClick={() => setFuel(i + 1)} whileTap={{ scaleY: 0.8 }}
                    animate={{ backgroundColor: i < fuel ? 'var(--accent)' : 'var(--line)' }} transition={{ ...springFast, delay: Math.abs(i - fuel) * 0.02 }}
                    style={{ flex: 1, height: 16, borderRadius: 4, border: 0, cursor: 'pointer', padding: 0 }} />
                ))}
              </div>
              <div className="ink2" style={{ fontSize: 13, marginTop: 10 }}>{fuel}/8 {fuel < 8 ? `· about ${(8 - fuel) * 7} L short` : '· full'}</div>
            </div>
            <div className="card" style={{ padding: 20 }}>
              <label className="cap" htmlFor="odo">Odometer (km)</label>
              <input id="odo" inputMode="numeric" value={odo} onChange={(e) => setOdo(e.target.value.replace(/\D/g, ''))} className="tab" style={{ display: 'block', marginTop: 8, border: 0, background: 'transparent', fontFamily: 'var(--display)', fontSize: 30, fontWeight: 800, width: '100%' }} />
              <div className="ink2" style={{ fontSize: 13 }}>Unlimited kilometres</div>
            </div>
          </div>

          <div className="card">
            <div className="row between">
              <h2 className="h2" style={{ fontSize: 20 }}>Walk-around</h2>
              <span className="muted small">Untick a zone to report new damage</span>
            </div>
            <div className="grid-2" style={{ marginTop: 14 }}>
              {ZONES.map((z) => {
                const ok = zones[z]
                return (
                  <motion.label key={z} className="check" animate={{ borderColor: ok ? 'var(--line)' : 'var(--danger)', backgroundColor: ok ? 'var(--surface)' : 'var(--danger-bg)' }} transition={springFast}
                    style={{ padding: '12px 14px', borderRadius: 12, border: '1.5px solid', fontSize: 14 }}>
                    <input type="checkbox" checked={ok} onChange={() => setZones((s) => ({ ...s, [z]: !s[z] }))} />
                    <span style={{ fontWeight: 700 }}>{z}</span>
                    <AnimatePresence mode="wait" initial={false}>
                      <motion.span key={String(ok)} initial={{ opacity: 0, x: 6 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -6 }} transition={springFast} className="row gap-6" style={{ marginLeft: 'auto', color: ok ? 'var(--ink-3)' : 'var(--danger)', fontWeight: ok ? 400 : 600 }}>
                        {ok ? (z === 'Interior' ? 'Clean' : 'No new damage') : <><TriangleAlert size={14} />New damage</>}
                      </motion.span>
                    </AnimatePresence>
                  </motion.label>
                )
              })}
            </div>
          </div>
        </div>

        <aside className="card sticky">
          <h2 className="h2">Final bill</h2>
          <div style={{ marginTop: 8 }}>
            {base !== undefined && <div className="money-row"><div>Booked total<div className="sub">Paid at pick-up</div></div><span className="amt">{eur(base)}</span></div>}
            <AnimatePresence initial={false}>
              {bill?.lines.map((l) => (
                <motion.div key={l.label} layout="position" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} transition={spring} style={{ overflow: 'hidden' }}>
                  <div className="money-row">
                    <div>{l.label}<div className="sub">{l.detail}</div></div>
                    <span className="amt" style={{ color: l.amount > 0 && l.label !== 'Tax on new charges' ? 'var(--danger)' : undefined }}>{signed(l.amount)}</span>
                  </div>
                </motion.div>
              ))}
            </AnimatePresence>
            {!bill && <Skeleton h={120} r={12} />}
          </div>
          <motion.div className="total-row" animate={{ opacity: busy ? 0.6 : 1 }}>
            <span style={{ fontSize: 16, fontWeight: 700 }}>New total</span>
            {bill && <AnimatedMoney value={bill.newTotal} className="total-amt" />}
          </motion.div>
          {bill && (
            <div className="ink2" style={{ fontSize: 14, marginTop: 4 }}>
              <strong className="tab" style={{ color: 'var(--ink)' }}>{eur(bill.chargeNow)}</strong> is charged to the card on file. The €300 hold is released.
            </div>
          )}
          <div className="stack gap-10" style={{ marginTop: 18 }}>
            <Button size="lg" full loading={close.isPending} disabled={!bill || busy || b?.stage === 'closed'} icon={<Check size={18} strokeWidth={2.5} />} onClick={() => close.mutate()}>
              {bill ? `Close booking and charge ${eur(bill.chargeNow)}` : 'Close booking'}
            </Button>
            {close.error && <Notice tone="red">{(close.error as Error).message}</Notice>}
            <Button variant="secondary" full onClick={() => toast('Fee waivers need a manager. Request sent.')}>Waive a fee…</Button>
          </div>
        </aside>
      </div>
    </div>
  )
}
