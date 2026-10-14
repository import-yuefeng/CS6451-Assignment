import { useMutation, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Calendar, CircleCheck, LogIn, Plus, SearchX, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { ApiError } from '../../api/client'
import { cancelBooking, updateBooking } from '../../api/endpoints'
import { qk, useBooking, useCatalog } from '../../api/hooks'
import type { Addon, Booking } from '../../api/types'
import { useToast } from '../../components/toast'
import { ADDON_ICON } from '../../components/icons'
import { AnimatedMoney, Button, Empty, Field, IconTile, Img, MoneyRow, Notice, Sheet, Skeleton, Timeline, TotalRow } from '../../components/ui'
import { useSignInPrompt } from '../../state/session'
import { eur, eurShort, fmtDateTime } from '../../lib/format'
import { fadeUp, springPop, stagger, swap } from '../../lib/motion'
import { useDraft } from '../../state/draft'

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

  if (isLoading) return <div className="page stack gap-24"><Skeleton w="40%" h={44} /><Skeleton h={120} r="var(--r-card)" /><Skeleton h={320} r="var(--r-card)" /></div>
  if (error instanceof ApiError && error.status === 401)
    return (
      <div className="page">
        <Empty icon={<LogIn size={28} strokeWidth={1.5} />} title="Sign in to see this booking" body={`Booking ${ref} belongs to a Roam account. Sign in with the email you booked with.`} action={<Button onClick={() => prompt.request()}>Sign in</Button>} />
      </div>
    )
  if (error || !b) return <div className="page"><Empty icon={<SearchX size={28} strokeWidth={1.5} />} title="We can’t find that booking" body={`There’s no booking ${ref} on this account. Check the reference in your confirmation email.`} /></div>

  const cancelled = b.status === 'cancelled'
  const toggleAddon = (id: Addon['id']) => {
    setPendingAddon(id)
    patch.mutate({ addonIds: b.addonIds.includes(id) ? b.addonIds.filter((x) => x !== id) : [...b.addonIds, id] })
  }
  const extras = b.quote.lines.filter((l) => l.kind === 'addon').reduce((s, l) => s + l.amount, 0)
  const rental = b.quote.lines.filter((l) => l.kind === 'base' || l.kind === 'multiplier').reduce((s, l) => s + l.amount, 0)
  const fees = b.quote.lines.filter((l) => l.kind === 'fee').reduce((s, l) => s + l.amount, 0)
  const tax = b.quote.lines.filter((l) => l.kind === 'tax').reduce((s, l) => s + l.amount, 0)

  const protection = catalog.data?.protections.find((p) => p.id === b.protectionId)
  const payment: [string, number][] = [['Rental, after discounts', rental], ['Fees', fees], ['Extras and protection', extras], ['Taxes and fees', tax]]

  return (
    <div className="page stack gap-24">
      <AnimatePresence>{isNew && !cancelled && <Celebrate ref_={b.ref} />}</AnimatePresence>

      <div className="page-head">
        <div>
          <div className="detail muted" style={{ fontWeight: 600 }}>Booking {b.ref}</div>
          <h1 className="h1">{cancelled ? 'This booking is cancelled' : `${b.trip.pickupCity} to ${b.trip.dropoffCity}, ${b.daysUntilPickup === 0 ? 'today' : b.daysUntilPickup === 1 ? 'tomorrow' : `in ${b.daysUntilPickup} days`}`}</h1>
        </div>
        {!cancelled && (
          <div className="row gap-12">
            <Button variant="secondary" icon={<Calendar size={16} />} onClick={() => { setNewTo(b.trip.to); setExtendOpen(true) }}>Change return</Button>
            <Button variant="danger" onClick={() => setCancelOpen(true)}>Cancel booking</Button>
          </div>
        )}
      </div>

      {cancelled ? <Notice tone="gold">Cancelled free of charge. The car has gone back to the pool.</Notice> : <div className="card table-wrap"><div style={{ minWidth: 560 }}><Timeline steps={b.timeline} /></div></div>}

      <motion.div className="trio" variants={stagger(0.05)} initial="hidden" animate="show">
        <motion.div variants={fadeUp} className="card stack gap-16">
          <Img src={b.vehicleClass.imageUrl} alt={b.vehicleClass.exampleModel} style={{ width: '100%', height: 170, objectFit: 'cover', borderRadius: 'var(--r-field)' }} />
          <h2 className="h2">{b.vehicleClass.exampleModel} or similar</h2>
          <dl className="defs">
            <dt>Pick-up</dt><dd>{b.trip.pickup} · {fmtDateTime(b.trip.from)}</dd>
            <dt>Where</dt><dd>{b.pickupPoint}</dd>
            <dt>Return</dt><dd><AnimatePresence mode="popLayout" initial={false}><motion.span key={b.trip.to} {...swap} style={{ display: 'inline-block' }}>{b.trip.dropoff} · {fmtDateTime(b.trip.to)}</motion.span></AnimatePresence></dd>
            <dt>Driver</dt><dd>{b.driver.firstName} {b.driver.lastName}</dd>
          </dl>
        </motion.div>

        <motion.div variants={fadeUp} className="card stack gap-8">
          <h2 className="h2">Protection and extras</h2>
          <p className="detail" style={{ margin: 0 }}>You can change these until pick-up. The total updates right away.</p>
          <ul className="list">
            {catalog.data?.addons.map((a) => {
              const on = b.addonIds.includes(a.id)
              const Icon = ADDON_ICON[a.id] ?? Plus
              return (
                <li key={a.id} className="row gap-12">
                  <IconTile on={on}><Icon size={18} /></IconTile>
                  <div className="grow">
                    <div className="title">{a.name}</div>
                    <div className="tab detail muted">{eurShort(a.perDay)} /day</div>
                  </div>
                  <Button variant="secondary" size="sm" disabled={cancelled} loading={pendingAddon === a.id} icon={on ? undefined : <Plus size={16} />} onClick={() => toggleAddon(a.id)}>{on ? 'Remove' : 'Add'}</Button>
                </li>
              )
            })}
            <li className="row gap-12">
              <IconTile on><ShieldCheck size={18} /></IconTile>
              <div className="grow">
                <div className="title">{protection?.name}</div>
                <div className="detail muted">{protection?.description}</div>
              </div>
            </li>
          </ul>
          <AnimatePresence>{patch.error && <Notice tone="red">{(patch.error as Error).message}</Notice>}</AnimatePresence>
        </motion.div>

        <motion.div variants={fadeUp} className="card stack gap-8">
          <h2 className="h2">Payment</h2>
          <div>
            <AnimatePresence initial={false}>
              {payment.filter(([, v]) => v !== 0).map(([l, v]) => <MoneyRow key={l} label={l} amount={<AnimatedMoney value={v} />} />)}
            </AnimatePresence>
            <TotalRow label={cancelled ? 'Charged' : 'Due at pick-up'} value={cancelled ? 0 : b.quote.total} />
          </div>
          {!cancelled && <div style={{ marginTop: 8 }}><Notice tone="green" icon={<CircleCheck size={18} />}>Free cancellation until {fmtDateTime(b.quote.freeCancelUntil)}</Notice></div>}
        </motion.div>
      </motion.div>

      <Sheet open={extendOpen} onClose={() => setExtendOpen(false)} title="Change your return"
        footer={<><Button variant="secondary" onClick={() => setExtendOpen(false)}>Keep it</Button><div className="grow"><Button full loading={patch.isPending} onClick={() => patch.mutate({ to: newTo })}>Save new return</Button></div></>}>
        <p className="body">Your price is recalculated by us straight away. Longer trips can drop into a cheaper length tier.</p>
        <Field label="Return date" type="datetime-local" icon={<Calendar size={18} />} value={newTo} onChange={(e) => setNewTo(e.target.value)} error={patch.error instanceof ApiError ? patch.error.fields.to : undefined} />
      </Sheet>

      <Sheet open={cancelOpen} onClose={() => setCancelOpen(false)} title="Cancel this booking?"
        footer={<><Button variant="secondary" onClick={() => setCancelOpen(false)}>Keep booking</Button><div className="grow"><Button variant="danger" full loading={cancel.isPending} onClick={() => cancel.mutate()}>Cancel for free</Button></div></>}>
        <p className="body">You’re inside the free window, so nothing is charged. The {b.vehicleClass.exampleModel} goes back to other customers right away.</p>
        <Notice tone="gold">You’d lose your {eur(b.quote.total)} price. The same trip may cost more if you book again later.</Notice>
      </Sheet>
    </div>
  )
}

function Celebrate({ ref_ }: { ref_: string }) {
  return (
    <motion.div className="card row gap-20" style={{ background: 'var(--accent)', color: 'var(--on-accent)' }} initial={{ opacity: 0, y: -12, scale: 0.98 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0 }} transition={springPop}>
      <svg width="56" height="56" viewBox="0 0 56 56" aria-hidden style={{ flexShrink: 0 }}>
        <motion.circle cx="28" cy="28" r="25" fill="none" stroke="currentColor" strokeWidth="3" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.5, ease: [0.65, 0, 0.35, 1] }} />
        <motion.path d="M17 29l7 7 15-16" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.3, delay: 0.4, ease: [0.65, 0, 0.35, 1] }} />
      </svg>
      <div>
        <div className="name-lg">You’re booked</div>
        <div style={{ opacity: 0.85, marginTop: 4 }}>Reference {ref_}. We’ve emailed the details and the pick-up directions.</div>
      </div>
    </motion.div>
  )
}
