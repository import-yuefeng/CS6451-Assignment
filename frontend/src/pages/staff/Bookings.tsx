import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Plus, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { checkoutBooking, getStaffBookings } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { BookingStage, StaffBookingsResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { ADDON_ICON } from '../../components/icons'
import { Button, LiveTag, Notice, Segmented, Skeleton } from '../../components/ui'
import { eur } from '../../lib/format'
import { rowDelay, spring, springFast } from '../../lib/motion'
import { useBranch } from '../../state/branch'

const STAGE: Record<BookingStage, { label: string; tone: 'blue' | 'neutral' | 'gold' | 'green' }> = {
  reserved: { label: 'Reserved', tone: 'blue' },
  on_road: { label: 'On the road', tone: 'neutral' },
  returned: { label: 'Returned · to inspect', tone: 'gold' },
  closed: { label: 'Closed', tone: 'green' },
}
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

  const tabs: { value: Filter; label: string; count?: number }[] = [
    { value: 'all', label: 'Today' },
    { value: 'reserved', label: 'Pick-ups', count: data?.counts.pickups },
    { value: 'on_road', label: 'On the road', count: data?.counts.on_road },
    { value: 'returned', label: 'To inspect', count: data?.counts.to_inspect },
    { value: 'closed', label: 'Closed this week', count: data?.counts.closed_week },
  ]
  const rows = (data?.bookings ?? []).filter((b) => filter === 'all' || b.stage === filter)

  return (
    <div className="page stack gap-20">
      <div className="page-head">
        <div>
          <h1 className="h1">Bookings · {data ? new Date(`${data.date}T12:00`).toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' }) : branch.code}</h1>
          <p className="lede">Reserved → picked up → on the road → returned → inspected → closed.</p>
        </div>
      </div>
      <Segmented tabs wrap label="Booking stage" value={filter} onChange={setFilter} options={tabs} />

      {error && <Notice tone="red">{(error as Error).message}</Notice>}

      <div className="card-sm card-flush table-wrap">
        <table className="data">
          <thead><tr><th>Booking</th><th>Customer</th><th>Car</th><th>When</th><th>Stage</th><th>Extras</th><th className="end">Total</th><th /></tr></thead>
          <tbody>
            {isLoading && [1, 2, 3, 4, 5].map((i) => <tr key={i}><td colSpan={8}><Skeleton h={18} /></td></tr>)}
            <AnimatePresence initial={false} mode="popLayout">
              {rows.map((b, i) => (
                <motion.tr key={b.ref} layout initial={{ opacity: 0, x: -12 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 12, transition: springFast }} transition={{ ...spring, delay: rowDelay(i) }}>
                  <td className="tab title">{b.ref}</td>
                  <td>{b.customer}</td>
                  <td className="ink2">{b.vehicle}</td>
                  <td className="ink2">{b.when}</td>
                  <td><LiveTag id={b.stage} tone={STAGE[b.stage].tone}>{STAGE[b.stage].label}</LiveTag></td>
                  <td>
                    <span className="row gap-8 ink2">
                      {b.addonIds.map((a) => { const I = ADDON_ICON[a] ?? Plus; return <I key={a} size={16} aria-label={a} /> })}
                      {b.protectionId === 'full' && <ShieldCheck size={16} aria-label="Full cover" />}
                      {!b.addonIds.length && b.protectionId !== 'full' && <span className="muted">—</span>}
                    </span>
                  </td>
                  <td className="tab title end">{eur(b.total)}</td>
                  <td className="end">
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
