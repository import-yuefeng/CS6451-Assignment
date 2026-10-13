import { useMutation, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Baby, Calendar, CircleCheck, LogIn, Navigation, Plus, SearchX, ShieldCheck, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { ApiError } from '../../api/client'
import { cancelBooking, updateBooking } from '../../api/endpoints'
import { qk, useBooking, useCatalog } from '../../api/hooks'
import type { Addon, Booking } from '../../api/types'
import { useToast } from '../../components/toast'
import { AnimatedMoney, Button, Empty, Field, Notice, Sheet, Skeleton, Timeline } from '../../components/ui'
import { useSignInPrompt } from '../../state/session'
import { eur, eurShort, fmtDateTime } from '../../lib/format'
import { fadeUp, spring, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'

const ICON: Record<Addon['id'], typeof Navigation> = { gps: Navigation, child_seat: Baby, extra_driver: UserPlus }

export default function BookingPage() {
  const { ref = '' } = useParams()
  const [params] = useSearchParams()
  const isNew = params.get('new') === '1'
  const { data: b, isLoading, error } = useBooking(ref)
  const catalog = useCatalog()
  const qc = useQueryClient()
  const toast = useToast()
  const [, dispatch] = useDraft()
  const prompt = useSignInPrompt()
  const [extendOpen, setExtendOpen] = useState(false)
  const [cancelOpen, setCancelOpen] = useState(false)
  const [newTo, setNewTo] = useState('')
  const [pendingAddon, setPendingAddon] = useState<string | null>(null)

  const save = (next: Booking) => qc.setQueryData(qk.booking(ref), next)
  const patch = useMutation({
    mutationFn: (p: Parameters<typeof updateBooking>[1]) => updateBooking(ref, p),
    onSuccess: (next) => { save(next); setExtendOpen(false) },
    onSettled: () => setPendingAddon(null),
  })
  const cancel = useMutation({
    mutationFn: () => cancelBooking(ref),
    onSuccess: (next) => { save(next); setCancelOpen(false); dispatch({ type: 'reset' }); toast('Booking cancelled. Nothing was charged.') },
  })

  if (isLoading) return <div className="page stack gap-20"><Skeleton w="40%" h={44} /><Skeleton h={120} r={20} /><Skeleton h={320} r={20} /></div>
  if (error instanceof ApiError && error.status === 401)
    return (
      <div className="page">
        <Empty icon={<LogIn size={30} strokeWidth={1.5} />} title="Sign in to see this booking" body={`Booking ${ref} belongs to a Roam account. Sign in with the email you booked with.`} action={<Button onClick={() => prompt.request()}>Sign in</Button>} />
      </div>
    )
  if (error || !b) return <div className="page"><Empty icon={<SearchX size={30} strokeWidth={1.5} />} title="We can’t find that booking" body={`There’s no booking ${ref} on this account. Check the reference in your confirmation email.`} /></div>

  const cancelled = b.status === 'cancelled'
  const toggleAddon = (id: Addon['id']) => {
    setPendingAddon(id)
    patch.mutate({ addonIds: b.addonIds.includes(id) ? b.addonIds.filter((x) => x !== id) : [...b.addonIds, id] })
  }
  const extras = b.quote.lines.filter((l) => l.kind === 'addon').reduce((s, l) => s + l.amount, 0)
  const rental = b.quote.lines.filter((l) => l.kind === 'base' || l.kind === 'multiplier').reduce((s, l) => s + l.amount, 0)
  const fees = b.quote.lines.filter((l) => l.kind === 'fee').reduce((s, l) => s + l.amount, 0)
  const tax = b.quote.lines.filter((l) => l.kind === 'tax').reduce((s, l) => s + l.amount, 0)

  return (
    <div className="page stack gap-24">
      <AnimatePresence>{isNew && !cancelled && <Celebrate ref_={b.ref} />}</AnimatePresence>

      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <div className="muted" style={{ fontSize: 14, fontWeight: 600 }}>Booking {b.ref}</div>
          <h1 className="h1">{cancelled ? 'This booking is cancelled' : `${b.trip.pickupCity} to ${b.trip.dropoffCity}, ${b.daysUntilPickup === 0 ? 'today' : b.daysUntilPickup === 1 ? 'tomorrow' : `in ${b.daysUntilPickup} days`}`}</h1>
        </div>
        {!cancelled && (
          <div className="row gap-10">
            <Button variant="secondary" icon={<Calendar size={16} />} onClick={() => { setNewTo(b.trip.to); setExtendOpen(true) }}>Change return</Button>
            <Button variant="danger" onClick={() => setCancelOpen(true)}>Cancel booking</Button>
          </div>
        )}
      </div>

      {cancelled ? <Notice tone="gold">Cancelled free of charge. The car has gone back to the pool.</Notice> : <div className="card" style={{ padding: 28 }}><Timeline steps={b.timeline} /></div>}

      <motion.div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr) 400px', gap: 20, alignItems: 'start' }} variants={stagger(0.07, 0.1)} initial="hidden" animate="show">
        <motion.div variants={fadeUp} className="card" style={{ padding: 18 }}>
          <img src={b.vehicleClass.imageUrl} alt={b.vehicleClass.exampleModel} style={{ width: '100%', height: 170, objectFit: 'cover', borderRadius: 14 }} />
          <div className="stack gap-14" style={{ marginTop: 16 }}>
            <h2 className="h2" style={{ fontSize: 20 }}>{b.vehicleClass.exampleModel} or similar</h2>
            <dl style={{ margin: 0, display: 'grid', gridTemplateColumns: '90px minmax(0,1fr)', gap: '10px 16px', fontSize: 14 }}>
              <dt className="muted">Pick-up</dt><dd style={{ margin: 0 }}>{b.trip.pickup} · {fmtDateTime(b.trip.from)}</dd>
              <dt className="muted">Where</dt><dd style={{ margin: 0 }}>{b.pickupPoint}</dd>
              <dt className="muted">Return</dt><dd style={{ margin: 0 }}><AnimatePresence mode="popLayout" initial={false}><motion.span key={b.trip.to} initial={{ opacity: 0, y: -8 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: 8 }} transition={spring} style={{ display: 'inline-block' }}>{b.trip.dropoff} · {fmtDateTime(b.trip.to)}</motion.span></AnimatePresence></dd>
              <dt className="muted">Driver</dt><dd style={{ margin: 0 }}>{b.driver.firstName} {b.driver.lastName}</dd>
            </dl>
          </div>
        </motion.div>

        <motion.div variants={fadeUp} className="card" style={{ padding: 22 }}>
          <h2 className="h2" style={{ fontSize: 20 }}>Protection and extras</h2>
          <p className="ink2" style={{ margin: '6px 0 4px', fontSize: 13 }}>You can change these until pick-up. The total updates right away.</p>
          {catalog.data?.addons.map((a) => {
            const on = b.addonIds.includes(a.id)
            const Icon = ICON[a.id]
            return (
              <div key={a.id} className="row gap-14 divider" style={{ padding: '14px 0' }}>
                <motion.span animate={{ backgroundColor: on ? 'var(--accent-bg)' : 'var(--sand)', color: on ? 'var(--accent)' : 'var(--ink-2)' }} style={{ display: 'grid', placeItems: 'center', width: 40, height: 40, borderRadius: 12 }}><Icon size={18} /></motion.span>
                <div className="grow">
                  <div style={{ fontSize: 15, fontWeight: 700 }}>{a.name}</div>
                  <div className="tab muted small">{eurShort(a.perDay)} a day</div>
                </div>
                <Button variant="secondary" size="sm" disabled={cancelled} loading={pendingAddon === a.id} icon={on ? undefined : <Plus size={15} />} onClick={() => toggleAddon(a.id)}>{on ? 'Remove' : 'Add'}</Button>
              </div>
            )
          })}
          <div className="row gap-14" style={{ padding: '14px 0 0' }}>
            <span style={{ display: 'grid', placeItems: 'center', width: 40, height: 40, borderRadius: 12, background: 'var(--accent-bg)', color: 'var(--accent)' }}><ShieldCheck size={18} /></span>
            <div className="grow">
              <div style={{ fontSize: 15, fontWeight: 700 }}>{catalog.data?.protections.find((p) => p.id === b.protectionId)?.name}</div>
              <div className="muted small">{catalog.data?.protections.find((p) => p.id === b.protectionId)?.description}</div>
            </div>
          </div>
          {patch.error && <div style={{ marginTop: 12 }}><Notice tone="red">{(patch.error as Error).message}</Notice></div>}
        </motion.div>

        <motion.div variants={fadeUp} className="card">
          <h2 className="h2" style={{ fontSize: 20 }}>Payment</h2>
          <div style={{ marginTop: 8 }}>
            {[['Rental, after discounts', rental], ['Fees', fees], ['Extras and protection', extras], ['Taxes and fees', tax]].filter(([, v]) => (v as number) !== 0).map(([l, v]) => (
              <div key={l as string} className="money-row"><span>{l}</span><AnimatedMoney value={v as number} className="amt" /></div>
            ))}
          </div>
          <div className="total-row">
            <span style={{ fontSize: 16, fontWeight: 700 }}>{cancelled ? 'Charged' : 'Due at pick-up'}</span>
            <AnimatedMoney value={cancelled ? 0 : b.quote.total} className="total-amt" style={{ fontSize: 32 }} />
          </div>
          {!cancelled && <div style={{ marginTop: 14 }}><Notice tone="green" icon={<CircleCheck size={16} />}>Free cancellation until {fmtDateTime(b.quote.freeCancelUntil)}</Notice></div>}
        </motion.div>
      </motion.div>

      <Sheet open={extendOpen} onClose={() => setExtendOpen(false)} title="Change your return"
        footer={<><Button variant="secondary" onClick={() => setExtendOpen(false)}>Keep it</Button><div className="grow"><Button full loading={patch.isPending} onClick={() => patch.mutate({ to: newTo })}>Save new return</Button></div></>}>
        <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>Your price is recalculated by us straight away. Longer trips can drop into a cheaper length tier.</p>
        <Field label="Return date" type="datetime-local" icon={<Calendar size={17} />} value={newTo} onChange={(e) => setNewTo(e.target.value)} error={patch.error instanceof ApiError ? patch.error.fields.to : undefined} />
      </Sheet>

      <Sheet open={cancelOpen} onClose={() => setCancelOpen(false)} title="Cancel this booking?"
        footer={<><Button variant="secondary" onClick={() => setCancelOpen(false)}>Keep booking</Button><div className="grow"><Button variant="danger" full loading={cancel.isPending} onClick={() => cancel.mutate()}>Cancel for free</Button></div></>}>
        <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>You’re inside the free window, so nothing is charged. The {b.vehicleClass.exampleModel} goes back to other customers right away.</p>
        <Notice tone="gold">You’d lose your {eur(b.quote.total)} price. The same trip may cost more if you book again later.</Notice>
      </Sheet>
    </div>
  )
}

function Celebrate({ ref_ }: { ref_: string }) {
  return (
    <motion.div className="card row gap-20" style={{ background: 'var(--accent)', color: 'var(--on-accent)', padding: '22px 28px' }} initial={{ opacity: 0, y: -16, scale: 0.98 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0 }} transition={{ type: 'spring', bounce: 0.25, duration: 0.6 }}>
      <svg width="56" height="56" viewBox="0 0 56 56" aria-hidden>
        <motion.circle cx="28" cy="28" r="25" fill="none" stroke="currentColor" strokeWidth="3" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.6, ease: [0.65, 0, 0.35, 1] }} />
        <motion.path d="M17 29l7 7 15-16" fill="none" stroke="currentColor" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.4, delay: 0.5, ease: [0.65, 0, 0.35, 1] }} />
      </svg>
      <div>
        <div style={{ fontFamily: 'var(--display)', fontSize: 28, fontWeight: 800, letterSpacing: '-0.02em' }}>You’re booked</div>
        <div style={{ opacity: 0.85 }}>Reference {ref_}. We’ve emailed the details and the pick-up directions.</div>
      </div>
    </motion.div>
  )
}
