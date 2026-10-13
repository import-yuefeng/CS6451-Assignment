import { useMutation, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { ArrowRight, Clock, Fuel, Gauge, Route, ShieldCheck, TriangleAlert, Users } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { createBooking } from '../../api/endpoints'
import { qk, useAvailability, useCatalog, useLocations, useQuote } from '../../api/hooks'
import type { Quote } from '../../api/types'
import { PricePanel } from '../../components/PricePanel'
import { AnimatedMoney, Button, Notice, PriceLines, Sheet } from '../../components/ui'
import { eur, fmtDateTime, daysBetween } from '../../lib/format'
import { fadeUp, spring, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'
import { tierName, useMe, useSignInPrompt } from '../../state/session'

const POLICY_ICON: Record<string, ReactNode> = {
  cancel: <Clock size={18} />, fuel: <Fuel size={18} />, late: <TriangleAlert size={18} />, mileage: <Gauge size={18} />, hold: <ShieldCheck size={18} />,
}

export default function ReviewPage() {
  const [draft] = useDraft()
  const nav = useNavigate()
  const [accepted, setAccepted] = useState(false)
  const [termsError, setTermsError] = useState('')
  const avail = useAvailability(draft.trip)
  const catalog = useCatalog()
  const locations = useLocations()
  const req = draft.classId ? { trip: draft.trip, classId: draft.classId, protectionId: draft.protectionId, addonIds: [...draft.addonIds].sort() } : null
  const quote = useQuote(req)
  const qc = useQueryClient()
  const { data: me } = useMe()
  const prompt = useSignInPrompt()
  const [priceChange, setPriceChange] = useState<{ from: Quote; to: Quote } | null>(null)

  const reserve = useMutation({
    mutationFn: (quoteId: string) => createBooking({ ...req!, quoteId, driver: draft.driver, acceptedTerms: accepted }),
    onSuccess: (b) => nav(`/bookings/${b.ref}?new=1`),
    onError: (e) => {
      if (!(e instanceof ApiError)) return
      if (e.fields.acceptedTerms) setTermsError(e.fields.acceptedTerms)
      if (e.code === 'price_changed' && e.detail?.quote && quote.data) {
        // Show the new price in the panel straight away, and ask before charging it.
        setPriceChange({ from: quote.data, to: e.detail.quote })
        qc.setQueryData(qk.quote(req!), e.detail.quote)
      }
    },
  })

  const onReserve = async () => {
    if (!quote.data) return
    if (!me && !(await prompt.request('Sign in to reserve. Your choices are kept.'))) return
    reserve.mutate(quote.data.quoteId)
  }

  if (!req) return <Navigate to="/cars" replace />
  const c = avail.data?.classes.find((x) => x.id === draft.classId)
  const prot = catalog.data?.protections.find((p) => p.id === draft.protectionId)
  const extras = catalog.data?.addons.filter((a) => draft.addonIds.includes(a.id)).map((a) => a.name) ?? []
  const place = (code: string) => locations.data?.find((l) => l.code === code)?.name ?? code
  const n = daysBetween(draft.trip.from, draft.trip.to)

  return (
    <div className="page split">
      <div className="stack gap-24">
        <h1 className="h1">Check everything, then reserve</h1>
        <motion.div className="card" style={{ padding: 28 }} variants={stagger(0.06, 0.05)} initial="hidden" animate="show">
          <motion.div variants={fadeUp} className="row gap-20 divider" style={{ paddingBottom: 20 }}>
            {c && <img src={c.imageUrl} alt={c.exampleModel} style={{ width: 200, height: 124, objectFit: 'cover', borderRadius: 14 }} />}
            <div>
              <div style={{ fontFamily: 'var(--display)', fontSize: 28, fontWeight: 800, letterSpacing: '-0.02em' }}>{c?.exampleModel ?? '…'}</div>
              <div className="ink2" style={{ fontSize: 15, marginTop: 4 }}>{c && `${c.name} or similar · ${c.seats} seats · ${c.bags} bags · ${c.efficiency}`}</div>
            </div>
          </motion.div>
          <Section title="Trip" icon={<Route size={20} />} to="/">
            Pick up at <strong>{place(draft.trip.pickup)}</strong> on {fmtDateTime(draft.trip.from)}
            <br />
            Return to <strong>{place(draft.trip.dropoff)}</strong> on {fmtDateTime(draft.trip.to)} · {n} days
          </Section>
          <Section title="Driver" icon={<Users size={20} />} to="/book/driver">
            {draft.driver.firstName} {draft.driver.lastName} · license checked{me ? ` · ${tierName(me.tier)} member` : ''}
          </Section>
          <Section title="Protection and extras" icon={<ShieldCheck size={20} />} to="/book/extras">
            {[prot?.name, ...extras].filter(Boolean).join(' · ')}
          </Section>
          <motion.div variants={fadeUp} style={{ paddingTop: 20 }}>
            <h2 className="h3">Before you go</h2>
            <ul style={{ listStyle: 'none', margin: '8px 0 0', padding: 0 }}>
              {catalog.data?.policies.map((p) => (
                <li key={p.id} className="row gap-12 divider" style={{ padding: '12px 0', alignItems: 'flex-start' }}>
                  <span style={{ color: 'var(--accent)', marginTop: 2 }}>{POLICY_ICON[p.id]}</span>
                  <div>
                    <div style={{ fontSize: 15, fontWeight: 700 }}>{p.title}</div>
                    <div className="ink2" style={{ fontSize: 14, lineHeight: 1.45, marginTop: 2 }}>{p.body}</div>
                  </div>
                </li>
              ))}
            </ul>
          </motion.div>
        </motion.div>
      </div>

      <PricePanel
        quote={quote.data}
        fetching={quote.isFetching}
        footer={
          <div className="stack gap-12">
            <label className="check" style={{ lineHeight: 1.45, color: 'var(--ink-2)', alignItems: 'flex-start' }}>
              <input type="checkbox" checked={accepted} onChange={(e) => { setAccepted(e.target.checked); setTermsError('') }} style={{ width: 20, height: 20, marginTop: 1 }} aria-invalid={!!termsError} />
              <span>I’ve read the <a href="#terms">rental terms</a> and the policies on this page.</span>
            </label>
            <AnimatePresence>{termsError && <motion.span className="field-error" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} transition={spring}>{termsError}</motion.span>}</AnimatePresence>
            {reserve.error && !(reserve.error instanceof ApiError && (reserve.error.fields.acceptedTerms || reserve.error.code === 'price_changed')) && <Notice tone="red">{(reserve.error as Error).message}</Notice>}
            <Button size="lg" full loading={reserve.isPending} disabled={!quote.data} onClick={onReserve}>
              {quote.data ? `Reserve for ${eur(quote.data.total)}` : 'Reserve'}
            </Button>
          </div>
        }
      />

      <Sheet open={!!priceChange} onClose={() => setPriceChange(null)} title="The price changed"
        footer={<><Button variant="secondary" onClick={() => { setPriceChange(null); nav('/book/extras') }}>Change extras</Button><div className="grow"><Button full loading={reserve.isPending} trail={<ArrowRight size={16} />} onClick={() => priceChange && reserve.mutate(priceChange.to.quoteId, { onSettled: () => setPriceChange(null) })}>Reserve for {priceChange ? eur(priceChange.to.total) : ''}</Button></div></>}>
        {priceChange && (
          <>
            <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>{(reserve.error as Error | null)?.message ?? 'Prices moved since you looked.'} Nothing has been booked yet.</p>
            <div className="card stack gap-8" style={{ padding: 18 }}>
              <div className="row between" style={{ alignItems: 'baseline' }}>
                <span className="muted" style={{ textDecoration: 'line-through' }}>{eur(priceChange.from.total)}</span>
                <AnimatedMoney value={priceChange.to.total} className="total-amt" style={{ fontSize: 30 }} />
              </div>
              <PriceLines lines={priceChange.to.lines.filter((l) => l.kind !== 'skipped')} />
            </div>
          </>
        )}
      </Sheet>
    </div>
  )
}

function Section({ title, icon, to, children }: { title: string; icon: ReactNode; to: string; children: ReactNode }) {
  return (
    <motion.section variants={fadeUp} className="divider" style={{ display: 'grid', gridTemplateColumns: '44px minmax(0,1fr) auto', gap: 16, alignItems: 'start', padding: '20px 0' }}>
      <span className="inset" style={{ display: 'grid', placeItems: 'center', width: 44, height: 44, borderRadius: 12, color: 'var(--ink-2)' }}>{icon}</span>
      <div>
        <div className="cap">{title}</div>
        <div style={{ marginTop: 6, fontSize: 16, lineHeight: 1.5 }}>{children}</div>
      </div>
      <Link to={to} style={{ fontSize: 14, fontWeight: 700 }}>Edit</Link>
    </motion.section>
  )
}
