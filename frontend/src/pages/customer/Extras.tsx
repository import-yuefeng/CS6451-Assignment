import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { ArrowRight, Baby, Briefcase, Check, Fuel, Navigation, UserPlus, Users, Zap } from 'lucide-react'
import { Navigate, useNavigate } from 'react-router'
import { useAvailability, useCatalog, useQuote } from '../../api/hooks'
import type { Addon } from '../../api/types'
import { PricePanel } from '../../components/PricePanel'
import { Button, Skeleton } from '../../components/ui'
import { eur, eurShort, fmtDateTime } from '../../lib/format'
import { fadeUp, spring, springFast, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'

const ADDON_ICON: Record<Addon['id'], typeof Navigation> = { gps: Navigation, child_seat: Baby, extra_driver: UserPlus }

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
      <div className="stack gap-28">
        <motion.div variants={stagger(0.06)} initial="hidden" animate="show">
          <motion.h1 variants={fadeUp} className="h1">Make the car fit the trip</motion.h1>
          <motion.p variants={fadeUp} className="lede">Protection and extras are per day. The price on the right updates as you choose, and you can still switch class.</motion.p>
        </motion.div>

        <LayoutGroup id="classes">
          <motion.div className="grid-3" variants={stagger(0.04, 0.1)} initial="hidden" animate="show" role="radiogroup" aria-label="Car class">
            {avail.isLoading && Array.from({ length: 6 }, (_, i) => <Skeleton key={i} h={250} r={16} />)}
            {avail.data?.classes.filter((c) => c.available > 0).map((c) => {
              const sel = c.id === draft.classId
              return (
                <motion.button
                  key={c.id}
                  variants={fadeUp}
                  role="radio"
                  aria-checked={sel}
                  onClick={() => dispatch({ type: 'class', classId: c.id })}
                  whileHover={{ y: -3 }}
                  whileTap={{ scale: 0.98 }}
                  transition={spring}
                  style={{ position: 'relative', textAlign: 'left', padding: 0, border: 0, borderRadius: 16, background: 'var(--surface)', boxShadow: 'var(--shadow)', cursor: 'pointer', overflow: 'visible' }}
                >
                  {sel && <motion.span layoutId="class-ring" transition={spring} style={{ position: 'absolute', inset: -2, borderRadius: 18, border: '2.5px solid var(--accent)', pointerEvents: 'none', zIndex: 2 }} />}
                  <div style={{ position: 'relative', overflow: 'hidden', borderRadius: '16px 16px 0 0' }}>
                    <img src={c.imageUrl} alt={c.exampleModel} style={{ width: '100%', height: 150, objectFit: 'cover' }} />
                    <span style={{ position: 'absolute', top: 12, right: 12, width: 24, height: 24, borderRadius: '50%', background: sel ? 'var(--accent)' : 'rgb(255 255 255 / .85)', border: sel ? 0 : '1.5px solid var(--line)', display: 'grid', placeItems: 'center', color: 'var(--on-accent)', transition: 'background-color 200ms ease' }}>
                      <AnimatePresence>{sel && <motion.span initial={{ scale: 0 }} animate={{ scale: 1 }} exit={{ scale: 0 }} transition={{ type: 'spring', bounce: 0.5, duration: 0.4 }} style={{ display: 'grid' }}><Check size={14} strokeWidth={3} /></motion.span>}</AnimatePresence>
                    </span>
                  </div>
                  <div className="stack gap-6" style={{ padding: '14px 16px 16px' }}>
                    <div className="row between" style={{ alignItems: 'baseline' }}>
                      <span style={{ fontFamily: 'var(--display)', fontSize: 19, fontWeight: 700 }}>{c.name}</span>
                      <span className="tab" style={{ fontSize: 17, fontWeight: 700 }}>{eur(c.perDay)}<span className="muted" style={{ fontSize: 12, fontWeight: 500 }}>/day</span></span>
                    </div>
                    <div className="ink2" style={{ fontSize: 13 }}>{c.exampleModel} or similar</div>
                    <div className="row gap-12 muted" style={{ fontSize: 12 }}>
                      <span className="row gap-4"><Users size={13} />{c.seats}</span>
                      <span className="row gap-4"><Briefcase size={13} />{c.bags}</span>
                      <span className="row gap-4">{c.power === 'electric' ? <Zap size={13} /> : <Fuel size={13} />}{c.efficiency}</span>
                    </div>
                  </div>
                </motion.button>
              )
            })}
          </motion.div>
        </LayoutGroup>

        <section className="stack gap-12">
          <h2 className="h2">How covered do you want to be?</h2>
          <LayoutGroup id="protection">
            <div className="row gap-12 wrap" role="radiogroup" aria-label="Protection">
              {catalog.data?.protections.map((p) => {
                const sel = p.id === draft.protectionId
                return (
                  <motion.button key={p.id} role="radio" aria-checked={sel} onClick={() => dispatch({ type: 'protection', id: p.id })} whileTap={{ scale: 0.98 }} transition={springFast}
                    className="stack gap-4" style={{ position: 'relative', isolation: 'isolate', flex: '1 1 200px', textAlign: 'left', padding: '14px 16px', borderRadius: 12, border: '1.5px solid var(--line)', background: 'var(--surface)', cursor: 'pointer' }}>
                    {sel && <motion.span layoutId="prot-bg" transition={spring} style={{ position: 'absolute', inset: -1.5, borderRadius: 12, border: '1.5px solid var(--accent)', background: 'var(--accent-bg)', zIndex: -1 }} />}
                    <span className="row between" style={{ fontWeight: 700, fontSize: 15 }}>
                      {p.name}
                      <span style={{ width: 18, height: 18, borderRadius: '50%', border: `2px solid ${sel ? 'var(--accent)' : 'var(--line)'}`, display: 'grid', placeItems: 'center', transition: 'border-color 200ms' }}>
                        <AnimatePresence>{sel && <motion.span initial={{ scale: 0 }} animate={{ scale: 1 }} exit={{ scale: 0 }} transition={springFast} style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--accent)' }} />}</AnimatePresence>
                      </span>
                    </span>
                    <span className="ink2" style={{ fontSize: 12, lineHeight: 1.45 }}>{p.description}</span>
                    <span className="tab" style={{ fontSize: 13, fontWeight: 600, color: sel ? 'var(--accent)' : 'var(--ink)' }}>{p.perDay ? `${eurShort(p.perDay)} a day` : 'Included'}</span>
                  </motion.button>
                )
              })}
            </div>
          </LayoutGroup>
        </section>

        <section className="stack gap-12">
          <h2 className="h2">Anything else?</h2>
          <div className="row gap-10 wrap">
            {catalog.data?.addons.map((a) => {
              const on = draft.addonIds.includes(a.id)
              const Icon = ADDON_ICON[a.id]
              return (
                <motion.button key={a.id} aria-pressed={on} onClick={() => dispatch({ type: 'toggleAddon', id: a.id })} whileTap={{ scale: 0.95 }} layout transition={spring}
                  animate={{ backgroundColor: on ? 'var(--accent)' : 'var(--surface)', color: on ? 'var(--on-accent)' : 'var(--ink)', borderColor: on ? 'var(--accent)' : 'var(--line)' }}
                  className="row gap-8" style={{ height: 44, padding: '0 16px 0 12px', borderRadius: 999, border: '1.5px solid', fontSize: 14, fontWeight: 600, cursor: 'pointer' }}>
                  <AnimatePresence mode="popLayout" initial={false}>
                    <motion.span key={on ? 'on' : 'off'} initial={{ scale: 0.3, rotate: -45, opacity: 0 }} animate={{ scale: 1, rotate: 0, opacity: 1 }} exit={{ scale: 0.3, opacity: 0 }} transition={springFast} style={{ display: 'grid' }}>
                      {on ? <Check size={16} strokeWidth={2.5} /> : <Icon size={16} strokeWidth={2} />}
                    </motion.span>
                  </AnimatePresence>
                  {a.name}
                  <span className="tab" style={{ fontWeight: 500, opacity: 0.8 }}>{eurShort(a.perDay)}/day</span>
                </motion.button>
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
            <div className="row gap-14">
              <AnimatePresence mode="popLayout" initial={false}>
                <motion.img key={chosen.id} src={chosen.imageUrl} alt="" initial={{ opacity: 0, scale: 0.9 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.9 }} transition={spring} style={{ width: 84, height: 60, objectFit: 'cover', borderRadius: 10 }} />
              </AnimatePresence>
              <div>
                <div style={{ fontFamily: 'var(--display)', fontSize: 20, fontWeight: 700 }}>{chosen.exampleModel}</div>
                <div className="ink2 small">{chosen.name} · {fmtDateTime(draft.trip.from)}</div>
              </div>
            </div>
          )
        }
        footer={<Button size="lg" full onClick={() => nav('/book/driver')} trail={<ArrowRight size={18} strokeWidth={2.25} />} disabled={!quote.data}>Next: your details</Button>}
      />
    </div>
  )
}
