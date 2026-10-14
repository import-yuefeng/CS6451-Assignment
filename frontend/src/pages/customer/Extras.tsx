import { AnimatePresence, motion } from 'motion/react'
import { ArrowRight, Briefcase, Fuel, Plus, Users, Zap } from 'lucide-react'
import { Navigate, useNavigate } from 'react-router'
import { useAvailability, useCatalog, useQuote } from '../../api/hooks'
import { PricePanel } from '../../components/PricePanel'
import { ADDON_ICON } from '../../components/icons'
import { Button, Chip, ChoiceCard, Img, PerDay, RadioGroup, Skeleton } from '../../components/ui'
import { eurShort, fmtDateTime } from '../../lib/format'
import { fadeUp, hoverLift, spring, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'

export default function ExtrasPage() {
  const [draft, dispatch] = useDraft()
  const nav = useNavigate()
  const avail = useAvailability(draft.trip)
  const catalog = useCatalog()
  const quote = useQuote(draft.classId ? { trip: draft.trip, classId: draft.classId, protectionId: draft.protectionId, addonIds: [...draft.addonIds].sort() } : null)

  if (!draft.classId) return <Navigate to="/cars" replace />
  const chosen = avail.data?.classes.find((c) => c.id === draft.classId)

  return (
    <div className="page split">
      <div className="stack gap-32">
        <motion.div variants={stagger()} initial="hidden" animate="show">
          <motion.h1 variants={fadeUp} className="h1">Make the car fit the trip</motion.h1>
          <motion.p variants={fadeUp} className="lede">Protection and extras are per day. The price on the right updates as you choose, and you can still switch class.</motion.p>
        </motion.div>

        <RadioGroup label="Car class" className="grid-3" value={draft.classId} onChange={(classId) => dispatch({ type: 'class', classId })} variants={stagger(0.05)} initial="hidden" animate="show">
          {avail.isLoading && Array.from({ length: 6 }, (_, i) => <Skeleton key={i} h={250} r="var(--r-tile)" />)}
          {avail.data?.classes.filter((c) => c.available > 0).map((c) => (
            <ChoiceCard key={c.id} value={c.id} variants={fadeUp} whileHover={hoverLift} className="zoom-on"
              media={<div className="zoom"><Img src={c.imageUrl} alt={c.exampleModel} style={{ width: '100%', height: 150, objectFit: 'cover' }} /></div>}>
              <div className="stack gap-4" style={{ padding: 16 }}>
                <div className="row between baseline gap-8">
                  <span className="name">{c.name}</span>
                  <PerDay amount={c.perDay} />
                </div>
                <div className="detail">{c.exampleModel} or similar</div>
                <div className="row gap-12 fine" style={{ marginTop: 4 }}>
                  <span className="row gap-4"><Users size={14} />{c.seats}</span>
                  <span className="row gap-4"><Briefcase size={14} />{c.bags}</span>
                  <span className="row gap-4">{c.power === 'electric' ? <Zap size={14} /> : <Fuel size={14} />}{c.efficiency}</span>
                </div>
              </div>
            </ChoiceCard>
          ))}
        </RadioGroup>

        <section className="stack gap-12">
          <h2 className="h2">How covered do you want to be?</h2>
          <RadioGroup label="Protection" className="choice-grid" value={draft.protectionId} onChange={(id) => dispatch({ type: 'protection', id })}>
            {!catalog.data && [1, 2, 3].map((i) => <Skeleton key={i} h={112} r="var(--r-field)" />)}
            {catalog.data?.protections.map((p) => (
              <ChoiceCard key={p.id} value={p.id} title={p.name} detail={p.description} foot={p.perDay ? <>{eurShort(p.perDay)} /day</> : 'Included'} />
            ))}
          </RadioGroup>
        </section>

        <section className="stack gap-12">
          <h2 className="h2">Anything else?</h2>
          <div className="row gap-8 wrap">
            {catalog.data?.addons.map((a) => {
              const Icon = ADDON_ICON[a.id] ?? Plus
              return (
                <Chip key={a.id} on={draft.addonIds.includes(a.id)} onChange={() => dispatch({ type: 'toggleAddon', id: a.id })} icon={<Icon size={16} strokeWidth={2} />} sub={<>{eurShort(a.perDay)} /day</>}>
                  {a.name}
                </Chip>
              )
            })}
          </div>
        </section>
      </div>

      <PricePanel
        quote={quote.data}
        fetching={quote.isFetching}
        header={
          chosen && (
            <div className="row gap-16">
              <AnimatePresence mode="popLayout" initial={false}>
                <motion.div key={chosen.id} initial={{ opacity: 0, scale: 0.9 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.9 }} transition={spring} style={{ flexShrink: 0 }}>
                  <Img src={chosen.imageUrl} className="thumb" />
                </motion.div>
              </AnimatePresence>
              <div style={{ minWidth: 0 }}>
                <div className="name">{chosen.exampleModel}</div>
                <div className="detail">{chosen.name} · {fmtDateTime(draft.trip.from)}</div>
              </div>
            </div>
          )
        }
        footer={<Button size="lg" full onClick={() => nav('/book/driver')} trail={<ArrowRight size={18} strokeWidth={2} />} disabled={!quote.data}>Next: your details</Button>}
      />
    </div>
  )
}
