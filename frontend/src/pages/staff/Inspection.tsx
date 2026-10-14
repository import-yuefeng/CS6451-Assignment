import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Check, ChevronRight, TriangleAlert } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { closeBooking, getStaffBooking, getVehicle, inspectReturn } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { InspectionRequest, InspectionResult } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, MoneyRow, Notice, RadioGroup, Skeleton, SkeletonRows, Tag, TotalRow, useSetRadio } from '../../components/ui'
import { eur, fmtDateTime, signed } from '../../lib/format'
import { springFast, swap } from '../../lib/motion'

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
    <div className="page stack gap-20">
      <nav className="crumbs" aria-label="Breadcrumb">
        <Link to="/staff/bookings" className="link">Bookings</Link>
        <ChevronRight size={14} color="var(--ink-3)" />
        <span className="ink2">{ref}</span>
      </nav>
      <div className="page-head">
        <div>
          <h1 className="h1">Return inspection</h1>
          <div className="lede">{b ? `${b.customer} · ${b.vehicle} · due back ${fmtDateTime(b.to)}` : <Skeleton w={320} h={24} />}</div>
        </div>
        {b && <Tag tone={b.stage === 'returned' ? 'gold' : b.stage === 'closed' ? 'green' : 'neutral'}>{b.stage === 'returned' ? 'Returned · to inspect' : b.stage === 'on_road' ? 'Checking in' : b.stage === 'closed' ? 'Closed' : 'Reserved'}</Tag>}
      </div>

      <div className="split split-tight">
        <div className="stack gap-20">
          <div className="grid-3">
            <div className="card stack gap-8">
              <label className="cap" htmlFor="ret">Returned</label>
              <input id="ret" type="datetime-local" value={returnedAt} onChange={(e) => setReturnedAt(e.target.value)} className="plain-input tab" />
              <AnimatePresence mode="wait" initial={false}>
                <motion.div key={late > 29 ? 'late' : 'ok'} {...swap} className="detail" style={{ fontWeight: 600, color: late > 29 ? 'var(--danger)' : 'var(--accent)' }}>
                  {late > 29 ? `${Math.floor(late / 60)} h ${late % 60} min after ${b!.to.slice(11, 16)}` : late > 0 ? 'Inside the 29-min grace' : 'On time'}
                </motion.div>
              </AnimatePresence>
            </div>
            <div className="card stack gap-8">
              <div className="cap">Fuel</div>
              {/* Same 26px line as the two inputs beside it, so the three captions below line up. */}
              <RadioGroup label="Fuel level in eighths" className="row gap-4" style={{ height: 26 }} value={fuel} onChange={setFuel}>
                {Array.from({ length: 8 }, (_, i) => <FuelBar key={i} n={i + 1} level={fuel} />)}
              </RadioGroup>
              <div className="detail">{fuel}/8 {fuel < 8 ? `· about ${(8 - fuel) * 7} L short` : '· full'}</div>
            </div>
            <div className="card stack gap-8">
              <label className="cap" htmlFor="odo">Odometer (km)</label>
              <input id="odo" inputMode="numeric" value={odo} onChange={(e) => setOdo(e.target.value.replace(/\D/g, ''))} className="plain-input tab" />
              <div className="detail">Unlimited kilometres</div>
            </div>
          </div>

          <div className="card stack gap-16">
            <div className="row between wrap gap-8">
              <h2 className="h2">Walk-around</h2>
              <span className="detail muted">Untick a zone to report new damage</span>
            </div>
            <div className="grid-2">
              {ZONES.map((z) => {
                const ok = zones[z]
                return (
                  <label key={z} className="choice check" data-tone={ok ? undefined : 'danger'} style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
                    <input type="checkbox" checked={ok} onChange={() => setZones((s) => ({ ...s, [z]: !s[z] }))} />
                    <span className="title" style={{ fontSize: 14 }}>{z}</span>
                    <AnimatePresence mode="wait" initial={false}>
                      <motion.span key={String(ok)} initial={{ opacity: 0, x: 6 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -6 }} transition={springFast} className="row gap-8" style={{ marginLeft: 'auto', color: ok ? 'var(--ink-3)' : 'var(--danger)', fontWeight: ok ? 400 : 600 }}>
                        {ok ? (z === 'Interior' ? 'Clean' : 'No new damage') : <><TriangleAlert size={14} />New damage</>}
                      </motion.span>
                    </AnimatePresence>
                  </label>
                )
              })}
            </div>
          </div>
        </div>

        <aside className="card sticky stack gap-8">
          <h2 className="h3">Final bill</h2>
          <div>
            {base !== undefined && <div className="money-row"><div>Booked total<div className="sub">Paid at pick-up</div></div><span className="amt">{eur(base)}</span></div>}
            <AnimatePresence initial={false}>
              {bill?.lines.map((l) => (
                <MoneyRow key={l.label} label={l.label} detail={l.detail} amount={signed(l.amount)} tone={l.amount > 0 && l.label !== 'Tax on new charges' ? 'charge' : undefined} />
              ))}
            </AnimatePresence>
            {!bill && <SkeletonRows n={3} />}
            <TotalRow label="New total" value={bill?.newTotal} stale={busy} />
          </div>
          {bill && (
            <p className="detail" style={{ margin: 0 }}>
              <strong className="tab" style={{ color: 'var(--ink)' }}>{eur(bill.chargeNow)}</strong> is charged to the card on file. The card hold is released.
            </p>
          )}
          <div className="stack gap-12" style={{ marginTop: 8 }}>
            <Button size="lg" full loading={close.isPending} disabled={!bill || busy || b?.stage === 'closed'} icon={<Check size={18} strokeWidth={2.5} />} onClick={() => close.mutate()}>
              {bill ? `Close booking and charge ${eur(bill.chargeNow)}` : 'Close booking'}
            </Button>
            <AnimatePresence>{close.error && <Notice tone="red">{(close.error as Error).message}</Notice>}</AnimatePresence>
            <Button variant="secondary" full onClick={() => toast('Fee waivers need a manager. Request sent.')}>Waive a fee…</Button>
          </div>
        </aside>
      </div>
    </div>
  )
}

function FuelBar({ n, level }: { n: number; level: number }) {
  return (
    <motion.button type="button" role="radio" aria-checked={level === n} aria-label={`${n}/8`} tabIndex={level === n ? 0 : -1} onClick={useSetRadio(n)} whileTap={{ scaleY: 0.8 }}
      animate={{ backgroundColor: n <= level ? 'var(--accent)' : 'var(--line)' }} transition={{ ...springFast, delay: Math.abs(n - 1 - level) * 0.02 }}
      style={{ flex: 1, height: 16, borderRadius: 4, border: 0, cursor: 'pointer', padding: 0 }} />
  )
}
