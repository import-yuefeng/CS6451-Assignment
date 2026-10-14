import { AnimatePresence, motion } from 'motion/react'
import { ArrowRight, ArrowUpDown, Briefcase, Clock, Cog, Fuel, Users, Zap, CarFront } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import { useAvailability } from '../../api/hooks'
import type { Power, VehicleClass } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Empty, Img, Notice, PerDay, PillSelect, Segmented, Skeleton, Tag } from '../../components/ui'
import { eur, eurShort } from '../../lib/format'
import { fadeUp, hoverLift, pop, spring, springFast, stagger } from '../../lib/motion'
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

  const filtered = classes.size > 0 || powers.size > 0 || minSeats > 2
  const clear = () => { setClasses(new Set()); setPowers(new Set()); setMinSeats(2) }

  return (
    <div className="page split-left">
      <aside className="card-sm stack gap-20 sticky" style={{ padding: 20 }}>
        <div className="row between" style={{ minHeight: 'var(--h-sm)' }}>
          <h2 className="h3">Filters</h2>
          <AnimatePresence>
            {filtered && (
              <motion.div {...pop} transition={springFast}>
                <Button variant="ghost" size="sm" onClick={clear}>Clear</Button>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
        <fieldset className="stack" style={{ border: 0, margin: 0, padding: 0 }}>
          <legend className="cap" style={{ marginBottom: 4 }}>Class</legend>
          {(data?.classes ?? []).map((c) => (
            <label key={c.id} className="check check-row" style={{ color: c.available === 0 ? 'var(--ink-3)' : undefined }}>
              <input type="checkbox" checked={classes.has(c.id)} onChange={() => toggle(classes, c.id, setClasses)} />
              {c.name}
              <span className="tab muted" style={{ marginLeft: 'auto' }}>{c.available}</span>
            </label>
          ))}
          {isLoading && <div className="stack gap-20" style={{ padding: '12px 0' }}>{[1, 2, 3, 4, 5, 6].map((i) => <Skeleton key={i} h={18} />)}</div>}
        </fieldset>
        <fieldset className="stack" style={{ border: 0, margin: 0, padding: 0 }}>
          <legend className="cap" style={{ marginBottom: 4 }}>Power</legend>
          {POWERS.map(([p, l]) => (
            <label key={p} className="check check-row">
              <input type="checkbox" checked={powers.has(p)} onChange={() => toggle(powers, p, setPowers)} />
              {l}
              <span className="tab muted" style={{ marginLeft: 'auto' }}>{data?.facets.power[p] ?? ''}</span>
            </label>
          ))}
        </fieldset>
        <div className="stack gap-8">
          <div className="cap">Seats</div>
          <Segmented label="Minimum seats" track fill value={minSeats} onChange={setMinSeats} options={SEATS.map((n) => ({ value: n, label: `${n}+` }))} />
        </div>
      </aside>

      <div className="stack gap-16">
        <div className="page-head">
          <div>
            <h1 className="h1">{isLoading ? 'Finding cars…' : `${total} cars at ${draft.trip.pickup} for your dates`}</h1>
            <p className="lede">
              {me && me.tier !== 'blue' ? `Prices include your ${tierName(me.tier)} discount. ` : me === null ? 'Members pay less: sign in to see your price. ' : ''}
              Taxes appear on the next step, never as a surprise at the end.
            </p>
          </div>
          <PillSelect label="Sort" icon={<ArrowUpDown size={16} />} value={sort} onChange={(v) => setSort(v as 'price' | 'seats')} options={[['price', 'Lowest price'], ['seats', 'Most seats']]} />
        </div>

        {error && <Notice tone="red">We couldn’t load cars right now. {(error as Error).message}</Notice>}

        {isLoading && Array.from({ length: 4 }, (_, i) => <ResultSkeleton key={i} />)}

        <motion.div className="stack gap-16" initial="hidden" animate="show" variants={stagger()}>
          <AnimatePresence mode="popLayout">
            {list.map((c) => (
              <ResultCard key={c.id} c={c} days={data!.days} onChoose={() => choose(c)} onNotify={() => toast(`We’ll email you if a ${c.name} frees up.`)} selected={draft.classId === c.id} />
            ))}
          </AnimatePresence>
        </motion.div>

        {data && list.length === 0 && (
          <Empty icon={<CarFront size={28} strokeWidth={1.5} />} title="No cars match these filters" body="Try fewer filters, or a smaller seat count." action={<Button variant="secondary" onClick={clear}>Clear filters</Button>} />
        )}
      </div>
    </div>
  )
}

const SPEC = { size: 16, color: 'var(--ink-3)' }

function ResultCard({ c, days, onChoose, onNotify, selected }: { c: VehicleClass; days: number; onChoose: () => void; onNotify: () => void; selected: boolean }) {
  const sold = c.available === 0
  return (
    <motion.article
      layout
      variants={fadeUp}
      exit={{ opacity: 0, scale: 0.97, transition: springFast }}
      transition={spring}
      whileHover={sold ? undefined : hoverLift}
      className={`card-sm row wrap gap-20 ${sold ? '' : 'zoom-on'}`}
      style={{ paddingRight: 24, opacity: sold ? 0.72 : 1 }}
    >
      <div className="zoom" style={{ borderRadius: 'var(--r-field)', flexShrink: 0 }}>
        <Img src={c.imageUrl} alt={c.exampleModel} style={{ width: 220, height: 136, objectFit: 'cover', filter: sold ? 'grayscale(.8)' : undefined }} />
      </div>
      <div className="stack gap-8" style={{ flex: '1 1 260px', minWidth: 0 }}>
        <div className="row gap-12 wrap">
          <span className="name-lg" style={{ fontSize: 24, fontWeight: 700 }}>{c.name}</span>
          {c.badge && <Tag tone={c.badge.kind === 'best' ? 'green' : 'red'}>{c.badge.label}</Tag>}
          {selected && <Tag tone="gold">Your pick</Tag>}
        </div>
        <div className="ink2" style={{ fontSize: 14 }}>{c.exampleModel} or similar</div>
        <div className="row wrap detail" style={{ gap: '4px 16px', marginTop: 4, whiteSpace: 'nowrap' }}>
          <span className="row gap-8"><Users {...SPEC} />{c.seats} seats</span>
          <span className="row gap-8"><Briefcase {...SPEC} />{c.bags} bags</span>
          <span className="row gap-8"><Cog {...SPEC} />{c.transmission}</span>
          <span className="row gap-8">{c.power === 'electric' ? <Zap {...SPEC} /> : <Fuel {...SPEC} />}{c.efficiency}</span>
        </div>
      </div>
      <div className="row gap-20" style={{ marginLeft: 'auto' }}>
        {sold ? (
          <>
            <div style={{ textAlign: 'right' }}>
              <div className="title">Sold out for these dates</div>
              <div className="detail muted">Try a day later, or a different class</div>
            </div>
            <Button variant="secondary" size="sm" icon={<Clock size={16} />} onClick={onNotify}>Tell me if one frees up</Button>
          </>
        ) : (
          <>
            <div style={{ textAlign: 'right' }}>
              <PerDay amount={c.perDay} large />
              <div className="tab detail">
                {eur(c.rentalTotal)} for {days} {days === 1 ? 'day' : 'days'}{c.oneWayFee ? ` · + ${eurShort(c.oneWayFee)} one-way` : ''}
              </div>
            </div>
            <Button variant={c.badge?.kind === 'best' ? 'primary' : 'secondary'} size="sm" onClick={onChoose} trail={<ArrowRight size={16} strokeWidth={2} />}>Choose</Button>
          </>
        )}
      </div>
    </motion.article>
  )
}

function ResultSkeleton() {
  return (
    <div className="card-sm row gap-20">
      <Skeleton w={220} h={136} r="var(--r-field)" />
      <div className="stack gap-12 grow">
        <Skeleton w="30%" h={22} />
        <Skeleton w="45%" />
        <Skeleton w="60%" />
      </div>
      <Skeleton w={120} h={40} r="var(--r-pill)" />
    </div>
  )
}
