import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { Baby, Navigation, ShieldCheck, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { checkoutBooking, getStaffBookings } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { BookingStage, StaffBookingsResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Notice, Skeleton, Tag } from '../../components/ui'
import { eur } from '../../lib/format'
import { spring } from '../../lib/motion'
import { useBranch } from '../../state/branch'

const STAGE: Record<BookingStage, { label: string; tone: 'blue' | 'neutral' | 'gold' | 'green' }> = {
  reserved: { label: 'Reserved', tone: 'blue' },
  on_road: { label: 'On the road', tone: 'neutral' },
  returned: { label: 'Returned · to inspect', tone: 'gold' },
  closed: { label: 'Closed', tone: 'green' },
}
const ADDON_ICON = { gps: Navigation, child_seat: Baby, extra_driver: UserPlus }
type Filter = 'all' | BookingStage

export default function BookingsPage() {
  const nav = useNavigate()
  const qc = useQueryClient()
  const toast = useToast()
  const [filter, setFilter] = useState<Filter>('all')
  const { branch } = useBranch()
  const key = [...qk.staffBookings, branch.code] as const
  const { data, isLoading, error } = useQuery({ queryKey: key, queryFn: () => getStaffBookings(branch.code) })

  const checkout = useMutation({
    mutationFn: checkoutBooking,
    onSuccess: (r) => {
      qc.setQueryData<StaffBookingsResponse>(key, (old) => old && { ...old, bookings: old.bookings.map((b) => (b.ref === r.ref ? { ...b, stage: r.stage, when: 'Picked up just now' } : b)) })
      toast(`${r.ref} checked out. Keys handed over.`)
    },
    onError: (e) => toast((e as Error).message, 'error'),
  })

  const tabs: [Filter, string, number | undefined][] = [
    ['all', 'Today', undefined],
    ['reserved', 'Pick-ups', data?.counts.pickups],
    ['on_road', 'On the road', data?.counts.on_road],
    ['returned', 'To inspect', data?.bookings.filter((b) => b.stage === 'returned').length],
    ['closed', 'Closed this week', data?.counts.closed_week],
  ]
  const rows = (data?.bookings ?? []).filter((b) => filter === 'all' || b.stage === filter)

  return (
    <div className="page stack gap-18" style={{ paddingTop: 12 }}>
      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <h1 className="h1">Bookings · {data ? new Date(`${data.date}T12:00`).toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' }) : branch.code}</h1>
          <p className="lede">Reserved → picked up → on the road → returned → inspected → closed.</p>
        </div>
      </div>
      <LayoutGroup id="booking-tabs">
        <div className="row gap-8 wrap" role="tablist">
          {tabs.map(([k, label, n]) => {
            const on = filter === k
            return (
              <motion.button key={k} role="tab" aria-selected={on} onClick={() => setFilter(k)} whileTap={{ scale: 0.96 }}
                className="row gap-8" style={{ position: 'relative', isolation: 'isolate', height: 40, padding: '0 16px', borderRadius: 999, border: '1.5px solid var(--line)', background: 'var(--surface)', fontSize: 14, fontWeight: 600, cursor: 'pointer', color: on ? 'var(--on-accent)' : 'var(--ink)', transition: 'color 200ms' }}>
                {on && <motion.span layoutId="tab-pill" transition={spring} style={{ position: 'absolute', inset: -1.5, borderRadius: 999, background: 'var(--accent)', zIndex: -1 }} />}
                {label}
                {n !== undefined && <span className="tab" style={{ opacity: 0.7 }}>{n}</span>}
              </motion.button>
            )
          })}
        </div>
      </LayoutGroup>

      {error && <Notice tone="red">{(error as Error).message}</Notice>}

      <div className="card-sm" style={{ overflow: 'hidden' }}>
        <table className="data">
          <thead><tr><th>Booking</th><th>Customer</th><th>Car</th><th>When</th><th>Stage</th><th>Extras</th><th style={{ textAlign: 'right' }}>Total</th><th /></tr></thead>
          <tbody>
            {isLoading && [1, 2, 3, 4, 5].map((i) => <tr key={i}><td colSpan={8}><Skeleton h={18} /></td></tr>)}
            <AnimatePresence initial={false} mode="popLayout">
              {rows.map((b, i) => (
                <motion.tr key={b.ref} layout initial={{ opacity: 0, x: -12 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 12 }} transition={{ ...spring, delay: i * 0.03 }}>
                  <td className="tab" style={{ fontWeight: 700 }}>{b.ref}</td>
                  <td>{b.customer}</td>
                  <td className="ink2">{b.vehicle}</td>
                  <td className="ink2">{b.when}</td>
                  <td>
                    <AnimatePresence mode="popLayout" initial={false}>
                      <motion.span key={b.stage} initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} exit={{ scale: 0.6, opacity: 0 }} transition={{ type: 'spring', bounce: 0.4, duration: 0.4 }} style={{ display: 'inline-block' }}>
                        <Tag tone={STAGE[b.stage].tone}>{STAGE[b.stage].label}</Tag>
                      </motion.span>
                    </AnimatePresence>
                  </td>
                  <td>
                    <span className="row gap-8" style={{ color: 'var(--ink-2)' }}>
                      {b.addonIds.map((a) => { const I = ADDON_ICON[a]; return <I key={a} size={16} aria-label={a} /> })}
                      {b.protectionId === 'full' && <ShieldCheck size={16} aria-label="Full cover" />}
                      {!b.addonIds.length && b.protectionId !== 'full' && <span className="muted">—</span>}
                    </span>
                  </td>
                  <td className="tab" style={{ textAlign: 'right', fontWeight: 700 }}>{eur(b.total)}</td>
                  <td style={{ textAlign: 'right' }}>
                    {b.stage === 'reserved' && <Button size="sm" loading={checkout.isPending && checkout.variables === b.ref} onClick={() => checkout.mutate(b.ref)}>Check out</Button>}
                    {b.stage === 'returned' && <Button size="sm" onClick={() => nav(`/staff/bookings/${b.ref}/inspect`)}>Inspect</Button>}
                    {b.stage === 'on_road' && <Button size="sm" variant="secondary" onClick={() => nav(`/staff/bookings/${b.ref}/inspect`)}>Check in</Button>}
                    {b.stage === 'closed' && <Button size="sm" variant="secondary" onClick={() => toast(`Receipt for ${b.ref} sent to ${b.customer}`)}>Receipt</Button>}
                  </td>
                </motion.tr>
              ))}
            </AnimatePresence>
          </tbody>
        </table>
      </div>
    </div>
  )
}
