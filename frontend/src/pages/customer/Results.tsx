import { AnimatePresence, motion } from 'motion/react'
import { ArrowRight, ArrowUpDown, Briefcase, Clock, Cog, Fuel, Users, Zap, CarFront } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import { useAvailability } from '../../api/hooks'
import type { Power, VehicleClass } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Empty, Notice, Skeleton, Tag } from '../../components/ui'
import { eur, eurShort } from '../../lib/format'
import { fadeUp, spring, springFast } from '../../lib/motion'
import { useDraft } from '../../state/draft'
import { tierName, useMe } from '../../state/session'

const POWERS: [Power, string][] = [['gas', 'Petrol'], ['hybrid', 'Hybrid'], ['electric', 'Electric']]
const SEATS = [2, 4, 5, 7]

export default function ResultsPage() {
  const [draft, dispatch] = useDraft()
  const nav = useNavigate()
  const toast = useToast()
  const { data, isLoading, error } = useAvailability(draft.trip)
  const { data: me } = useMe()
  const [classes, setClasses] = useState<Set<string>>(new Set())
  const [powers, setPowers] = useState<Set<Power>>(new Set())
  const [minSeats, setMinSeats] = useState(2)
  const [sort, setSort] = useState<'price' | 'seats'>('price')

  const list = useMemo(() => {
    const all = data?.classes ?? []
    return all
      .filter((c) => (classes.size === 0 || classes.has(c.id)) && (powers.size === 0 || powers.has(c.power)) && c.seats >= minSeats)
      .sort((a, b) => (a.available === 0 ? 1 : 0) - (b.available === 0 ? 1 : 0) || (sort === 'price' ? a.perDay - b.perDay : b.seats - a.seats))
  }, [data, classes, powers, minSeats, sort])

  const total = data?.classes.reduce((s, c) => s + c.available, 0) ?? 0
  const toggle = <T,>(set: Set<T>, v: T, apply: (s: Set<T>) => void) => {
    const n = new Set(set)
    if (n.has(v)) n.delete(v)
    else n.add(v)
    apply(n)
  }

  const choose = (c: VehicleClass) => {
    dispatch({ type: 'class', classId: c.id })
    nav('/book/extras')
  }

  return (
    <div className="page">
      <div style={{ display: 'grid', gridTemplateColumns: '280px minmax(0,1fr)', gap: 32, alignItems: 'start' }}>
        <aside className="card-sm stack gap-20 sticky" style={{ padding: 22 }}>
          <div className="row between">
            <h2 className="h3">Filters</h2>
            <AnimatePresence>
              {(classes.size > 0 || powers.size > 0 || minSeats > 2) && (
                <motion.button initial={{ opacity: 0, scale: 0.8 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.8 }} transition={springFast} className="btn btn-ghost btn-sm" onClick={() => { setClasses(new Set()); setPowers(new Set()); setMinSeats(2) }}>
                  Clear
                </motion.button>
              )}
            </AnimatePresence>
          </div>
          <fieldset className="stack" style={{ border: 0, margin: 0, padding: 0 }}>
            <legend className="cap" style={{ marginBottom: 4 }}>Class</legend>
            {(data?.classes ?? []).map((c) => (
              <label key={c.id} className="check" style={{ height: 36, color: c.available === 0 ? 'var(--ink-3)' : undefined }}>
                <input type="checkbox" checked={classes.has(c.id)} onChange={() => toggle(classes, c.id, setClasses)} />
                {c.name}
                <span className="tab muted" style={{ marginLeft: 'auto' }}>{c.available}</span>
              </label>
            ))}
            {isLoading && <div className="stack gap-12">{[1, 2, 3, 4, 5, 6].map((i) => <Skeleton key={i} h={18} />)}</div>}
          </fieldset>
          <fieldset className="stack" style={{ border: 0, margin: 0, padding: 0 }}>
            <legend className="cap" style={{ marginBottom: 4 }}>Power</legend>
            {POWERS.map(([p, l]) => (
              <label key={p} className="check" style={{ height: 36 }}>
                <input type="checkbox" checked={powers.has(p)} onChange={() => toggle(powers, p, setPowers)} />
                {l}
                <span className="tab muted" style={{ marginLeft: 'auto' }}>{data?.facets.power[p] ?? ''}</span>
              </label>
            ))}
          </fieldset>
          <div>
            <div className="cap" style={{ marginBottom: 8 }}>Seats</div>
            <div className="row gap-8" role="radiogroup" aria-label="Minimum seats">
              {SEATS.map((s) => (
                <motion.button key={s} role="radio" aria-checked={minSeats === s} whileTap={{ scale: 0.94 }} transition={springFast} onClick={() => setMinSeats(s)}
                  style={{ position: 'relative', isolation: 'isolate', flex: 1, height: 40, borderRadius: 999, border: '1.5px solid var(--line)', background: 'var(--surface)', fontSize: 14, fontWeight: 600, cursor: 'pointer', color: minSeats === s ? 'var(--accent)' : 'var(--ink)' }}>
                  {minSeats === s && <motion.span layoutId="seat-pill" transition={spring} style={{ position: 'absolute', inset: -1.5, borderRadius: 999, border: '1.5px solid var(--accent)', background: 'var(--accent-bg)', zIndex: -1 }} />}
                  {s}+
                </motion.button>
              ))}
            </div>
          </div>
        </aside>

        <div className="stack gap-16">
          <div className="row between" style={{ alignItems: 'flex-end' }}>
            <div>
              <h1 className="h1" style={{ fontSize: 36 }}>
                {isLoading ? 'Finding cars…' : `${total} cars at ${draft.trip.pickup} for your dates`}
              </h1>
              <p className="lede">
                {me && me.tier !== 'blue' ? `Prices include your ${tierName(me.tier)} discount. ` : me === null ? 'Members pay less: sign in to see your price. ' : ''}
                Taxes appear on the next step, never as a surprise at the end.
              </p>
            </div>
            <label className="row gap-8 card-sm" style={{ height: 40, padding: '0 14px', borderRadius: 999, fontSize: 14, fontWeight: 600, boxShadow: 'none', border: '1.5px solid var(--line)' }}>
              <ArrowUpDown size={15} />
              <select value={sort} onChange={(e) => setSort(e.target.value as 'price' | 'seats')} style={{ border: 0, background: 'transparent', fontWeight: 600, outline: 0 }} aria-label="Sort">
                <option value="price">Lowest price</option>
                <option value="seats">Most seats</option>
              </select>
            </label>
          </div>

          {error && <Notice tone="red">We couldn’t load cars right now. {(error as Error).message}</Notice>}

          {isLoading && Array.from({ length: 4 }, (_, i) => <ResultSkeleton key={i} />)}

          <motion.div className="stack gap-16" initial="hidden" animate="show" variants={{ show: { transition: { staggerChildren: 0.06 } } }}>
            <AnimatePresence mode="popLayout">
              {list.map((c) => (
                <ResultCard key={c.id} c={c} days={data!.days} onChoose={() => choose(c)} onNotify={() => toast(`We’ll email you if a ${c.name} frees up.`)} selected={draft.classId === c.id} />
              ))}
            </AnimatePresence>
          </motion.div>

          {data && list.length === 0 && (
            <Empty icon={<CarFront size={30} strokeWidth={1.5} />} title="No cars match these filters" body="Try fewer filters, or a smaller seat count." action={<Button variant="secondary" onClick={() => { setClasses(new Set()); setPowers(new Set()); setMinSeats(2) }}>Clear filters</Button>} />
          )}
        </div>
      </div>
    </div>
  )
}

function ResultCard({ c, days, onChoose, onNotify, selected }: { c: VehicleClass; days: number; onChoose: () => void; onNotify: () => void; selected: boolean }) {
  const sold = c.available === 0
  return (
    <motion.article
      layout
      variants={fadeUp}
      exit={{ opacity: 0, scale: 0.97, transition: springFast }}
      transition={spring}
      whileHover={sold ? undefined : { y: -3, boxShadow: 'var(--shadow-lift)' }}
      className="card-sm"
      style={{ display: 'grid', gridTemplateColumns: '220px minmax(0,1fr) auto', gap: 22, alignItems: 'center', padding: 14, paddingRight: 24, opacity: sold ? 0.72 : 1 }}
    >
      <div style={{ overflow: 'hidden', borderRadius: 14 }}>
        <motion.img src={c.imageUrl} alt={c.exampleModel} whileHover={sold ? undefined : { scale: 1.05 }} transition={spring} style={{ width: 220, height: 136, objectFit: 'cover', filter: sold ? 'grayscale(.8)' : undefined }} />
      </div>
      <div className="stack gap-8">
        <div className="row gap-10 wrap">
          <span style={{ fontFamily: 'var(--display)', fontSize: 24, fontWeight: 700, letterSpacing: '-0.015em' }}>{c.name}</span>
          {c.badge && <Tag tone={c.badge.kind === 'best' ? 'green' : 'red'}>{c.badge.label}</Tag>}
          {selected && <Tag tone="gold">Your pick</Tag>}
        </div>
        <div className="ink2" style={{ fontSize: 14 }}>{c.exampleModel} or similar</div>
        <div className="row wrap ink2" style={{ gap: '6px 16px', fontSize: 13, marginTop: 4, whiteSpace: 'nowrap' }}>
          <span className="row gap-6"><Users size={15} color="var(--ink-3)" />{c.seats} seats</span>
          <span className="row gap-6"><Briefcase size={15} color="var(--ink-3)" />{c.bags} bags</span>
          <span className="row gap-6"><Cog size={15} color="var(--ink-3)" />{c.transmission}</span>
          <span className="row gap-6">{c.power === 'electric' ? <Zap size={15} color="var(--ink-3)" /> : <Fuel size={15} color="var(--ink-3)" />}{c.efficiency}</span>
        </div>
      </div>
      <div className="row gap-20">
        {sold ? (
          <>
            <div style={{ textAlign: 'right', width: 210 }}>
              <div className="ink2" style={{ fontSize: 14, fontWeight: 600 }}>Sold out for these dates</div>
              <div className="muted small" style={{ marginTop: 4 }}>Try a day later, or a different class</div>
            </div>
            <Button variant="secondary" size="sm" icon={<Clock size={16} />} onClick={onNotify}>Tell me if one frees up</Button>
          </>
        ) : (
          <>
            <div style={{ textAlign: 'right' }}>
              <div className="tab" style={{ fontFamily: 'var(--display)', fontSize: 28, fontWeight: 800, letterSpacing: '-0.02em' }}>
                {eur(c.perDay)}<span style={{ fontSize: 14, fontWeight: 600, color: 'var(--ink-3)' }}> /day</span>
              </div>
              <div className="tab ink2" style={{ fontSize: 13 }}>
                {eur(c.rentalTotal)} for {days} days{c.oneWayFee ? ` · + ${eurShort(c.oneWayFee)} one-way` : ''}
              </div>
            </div>
            <Button variant={c.badge?.kind === 'best' ? 'primary' : 'secondary'} size="sm" onClick={onChoose} trail={<ArrowRight size={16} strokeWidth={2.25} />}>Choose</Button>
          </>
        )}
      </div>
    </motion.article>
  )
}

function ResultSkeleton() {
  return (
    <div className="card-sm row gap-20" style={{ padding: 14 }}>
      <Skeleton w={220} h={136} r={14} />
      <div className="stack gap-12 grow">
        <Skeleton w="30%" h={22} />
        <Skeleton w="45%" />
        <Skeleton w="60%" />
      </div>
      <Skeleton w={120} h={40} r={999} />
    </div>
  )
}
