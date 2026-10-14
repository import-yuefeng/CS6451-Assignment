import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion, Reorder, useDragControls } from 'motion/react'
import { GripVertical, Plus, RotateCcw } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { ApiError } from '../../api/client'
import { getPlugins, getSeasons, savePlugins, saveSeasons, simulatePrice } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { Addon, ClassId, LoyaltyTier, PricingPlugin, Protection, Quote, SeasonBand } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Notice, PillSelect, Skeleton, SkeletonRows, Switch, Tag, TotalRow } from '../../components/ui'
import { eur, signed } from '../../lib/format'
import { collapse, spring, springFast, swap } from '../../lib/motion'
import { useBranch } from '../../state/branch'
import { useStaffMe } from '../../state/session'

const KIND_LABEL: Record<PricingPlugin['kind'], string> = { base: 'Base', multiplier: '× Multiplier', per_day: '+ Per day', fee: '+ Fee', tax: '% Tax' }
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']

function multiplierFor(bands: SeasonBand[], md: string) {
  const b = bands.find((s) => (s.start <= s.end ? md >= s.start && md <= s.end : md >= s.start || md <= s.end))
  return b ? b.multiplier : 1
}

function shade(m: number) {
  // Cheaper months lean green, pricier months warm up. Lightness carries the meaning too.
  if (m < 1) return { bg: 'var(--accent-bg)', fg: 'var(--accent)' }
  if (m === 1) return { bg: 'var(--sand)', fg: 'var(--ink-2)' }
  // Capped at 60% so dark ink stays readable (≥4.5:1) on the warmest month.
  const t = Math.min(1, (m - 1) / 0.3)
  return { bg: `color-mix(in srgb, var(--warm) ${Math.round(10 + t * 50)}%, var(--gold-bg))`, fg: 'var(--ink)' }
}

export default function PricingPage() {
  const { data: staff } = useStaffMe()
  const isManager = staff?.role === 'manager'
  const qc = useQueryClient()
  const toast = useToast()
  const plugins = useQuery({ queryKey: qk.plugins, queryFn: getPlugins })
  const seasons = useQuery({ queryKey: qk.seasons, queryFn: getSeasons })
  const [order, setOrder] = useState<PricingPlugin[]>([])
  const [bands, setBands] = useState<SeasonBand[]>([])
  const [shake, setShake] = useState(0)

  useEffect(() => { if (plugins.data) setOrder(plugins.data) }, [plugins.data])
  useEffect(() => { if (seasons.data) setBands(seasons.data) }, [seasons.data])

  const dirtyPlugins = JSON.stringify(order.map((p) => [p.id, p.enabled])) !== JSON.stringify(plugins.data?.map((p) => [p.id, p.enabled]))
  const dirtyBands = JSON.stringify(bands) !== JSON.stringify(seasons.data)

  const publish = useMutation({
    mutationFn: async () => {
      if (dirtyPlugins) await savePlugins(order.map((p) => ({ id: p.id, enabled: p.enabled })))
      if (dirtyBands) await saveSeasons(bands)
    },
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['staff'] })
      toast('Pricing published. New quotes use it from now on.')
    },
    onError: () => setShake((s) => s + 1),
  })

  const monthMult = useMemo(() => MONTHS.map((_, i) => multiplierFor(bands, `${String(i + 1).padStart(2, '0')}-15`)), [bands])
  const fieldErr = publish.error instanceof ApiError ? publish.error.fields : {}

  return (
    <div className="page stack gap-20">
      <div className="page-head">
        <div>
          <h1 className="h1">Pricing</h1>
          <p className="lede">Plug-ins run top to bottom. Drag to reorder, switch off to skip. {isManager ? 'Changes go live after you publish.' : 'You can try changes here; a manager publishes them.'}</p>
        </div>
        <div className="row gap-12">
          <AnimatePresence>
            {(dirtyPlugins || dirtyBands) && (
              <motion.div initial={{ opacity: 0, x: 12 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 12 }} transition={springFast}>
                <Button variant="secondary" icon={<RotateCcw size={16} />} onClick={() => { setOrder(plugins.data ?? []); setBands(seasons.data ?? []); publish.reset() }}>Discard</Button>
              </motion.div>
            )}
          </AnimatePresence>
          <Button loading={publish.isPending} disabled={!isManager || (!dirtyPlugins && !dirtyBands)} title={isManager ? undefined : 'Only a manager can publish pricing'} onClick={() => publish.mutate()}>Publish changes</Button>
        </div>
      </div>

      <AnimatePresence>{publish.error && <Notice tone="red">{(publish.error as Error).message} {Object.values(fieldErr).join(' ')}</Notice>}</AnimatePresence>

      <div className="trio-wide">
        <motion.section className="inset stack gap-8" style={{ padding: 12, borderRadius: 'var(--r-card)' }} animate={shake ? { x: [0, -6, 6, -3, 3, 0] } : {}} key={shake} transition={{ duration: 0.35 }}>
          <div className="row between" style={{ paddingLeft: 4 }}>
            <span className="cap">Pipeline · all branches</span>
            <Button variant="ghost" size="sm" icon={<Plus size={16} />} onClick={() => toast('New plug-ins are registered by the backend team.')}>Add</Button>
          </div>
          {plugins.isLoading && <div className="stack gap-8">{[1, 2, 3, 4, 5, 6].map((i) => <Skeleton key={i} h={64} r="var(--r-field)" />)}</div>}
          <Reorder.Group axis="y" values={order} onReorder={setOrder} className="stack gap-8" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
            {order.map((p, i) => (
              <PluginRow key={p.id} p={p} index={order.filter((x, j) => j <= i && x.enabled).length} selected={p.id === 'season'} onToggle={() => setOrder((o) => o.map((x) => (x.id === p.id ? { ...x, enabled: !x.enabled } : x)))} />
            ))}
          </Reorder.Group>
        </motion.section>

        <section className="card stack gap-16">
          <div>
            <div className="row between gap-12">
              <h2 className="h2">Season calendar</h2>
              <Tag>× Multiplier</Tag>
            </div>
            <p className="detail" style={{ margin: '4px 0 0' }}>Multiplies the price by the band the pick-up date falls in. Dates outside every band use ×1.00.</p>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(12, minmax(0,1fr))', gap: 4, alignItems: 'end' }} role="img" aria-label="Multiplier by month">
            {MONTHS.map((m, i) => {
              const s = shade(monthMult[i])
              return (
                <div key={m} className="stack gap-8" style={{ alignItems: 'center' }}>
                  <motion.div className="tab" animate={{ backgroundColor: s.bg, color: s.fg, height: 32 + (monthMult[i] - 0.8) * 60 }} transition={spring}
                    style={{ width: '100%', borderRadius: 'var(--r-xs)', display: 'grid', placeItems: 'center', fontSize: 12, fontWeight: 700, outline: i === 9 ? '2px solid var(--accent)' : 'none', outlineOffset: 2 }}>
                    ×{monthMult[i].toFixed(2)}
                  </motion.div>
                  <span className="fine">{m}</span>
                </div>
              )
            })}
          </div>
          <table className="data">
            <thead><tr><th style={{ paddingLeft: 0 }}>Band</th><th>Dates</th><th className="end" style={{ paddingRight: 0 }}>Multiplier</th></tr></thead>
            <tbody>
              {bands.map((b) => (
                <tr key={b.id}>
                  <td className="title" style={{ paddingLeft: 0 }}>{b.name}</td>
                  <td className="ink2">{fmtMd(b.start)} – {fmtMd(b.end)}</td>
                  <td style={{ paddingRight: 0 }}>
                    <label className="field-box num" data-invalid={!!fieldErr[b.id] || undefined} style={{ marginLeft: 'auto' }}>
                      <span className="sr-only">{b.name} multiplier</span>
                      <span className="muted" aria-hidden>×</span>
                      <input className="tab" type="number" step="0.05" min="0.5" max="2" value={b.multiplier} aria-invalid={!!fieldErr[b.id]}
                        onChange={(e) => setBands((bs) => bs.map((x) => (x.id === b.id ? { ...x, multiplier: Number(e.target.value) } : x)))} />
                    </label>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>

        <Simulator key={JSON.stringify(plugins.data) + JSON.stringify(seasons.data)} />
      </div>
    </div>
  )
}

const fmtMd = (md: string) => new Date(`2026-${md}T12:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })

function PluginRow({ p, index, selected, onToggle }: { p: PricingPlugin; index: number; selected: boolean; onToggle: () => void }) {
  const controls = useDragControls()
  return (
    <Reorder.Item value={p} dragListener={false} dragControls={controls} transition={spring}
      whileDrag={{ scale: 1.03, boxShadow: 'var(--shadow-lift)', zIndex: 5 }}
      className="choice" data-on={selected || undefined}
      style={{ display: 'grid', gridTemplateColumns: '16px 28px minmax(0,1fr) auto', gap: 12, alignItems: 'center', padding: 12, cursor: 'default', borderColor: selected ? undefined : 'transparent' }}>
      <span onPointerDown={(e) => controls.start(e)} style={{ cursor: 'grab', color: 'var(--ink-3)', touchAction: 'none', display: 'grid' }} aria-label={`Drag ${p.name}`}><GripVertical size={16} /></span>
      <span className="tab" style={{ display: 'grid', placeItems: 'center', width: 28, height: 28, borderRadius: 'var(--r-xs)', background: 'var(--sand)', fontSize: 12, fontWeight: 700, overflow: 'hidden' }}>
        <AnimatePresence mode="popLayout" initial={false}>
          <motion.span key={p.enabled ? index : '–'} {...swap}>{p.enabled ? index : '–'}</motion.span>
        </AnimatePresence>
      </span>
      <div style={{ minWidth: 0, opacity: p.enabled ? 1 : 0.5, transition: 'opacity var(--dur-2) var(--ease-out)' }}>
        <div className="row gap-8 title" style={{ fontSize: 14, whiteSpace: 'nowrap' }}><span style={{ overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.name}</span><span className="fine" style={{ fontWeight: 400 }}>{KIND_LABEL[p.kind]}</span>{p.draft && <Tag tone="gold">Draft</Tag>}</div>
        <div className="fine" style={{ color: 'var(--ink-2)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.summary}</div>
      </div>
      <Switch on={p.enabled} onChange={onToggle} label={`${p.name} on`} />
    </Reorder.Item>
  )
}

function Simulator() {
  const { branch } = useBranch()
  const dropoff = branch.code === 'MUC' ? 'FRA' : 'MUC'
  const [classId, setClassId] = useState<ClassId>('suv')
  const [tier, setTier] = useState<LoyaltyTier>('gold')
  const [age, setAge] = useState(35)
  const [protectionId, setProt] = useState<Protection['id']>('full')
  const addonIds: Addon['id'][] = ['gps']
  const [quote, setQuote] = useState<Quote>()
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let live = true
    setBusy(true)
    simulatePrice({ trip: { pickup: branch.code, dropoff, from: '2026-10-16T10:00', to: '2026-10-20T10:00', driverAge: age }, classId, protectionId, addonIds, tier })
      .then((q) => live && setQuote(q))
      .finally(() => live && setBusy(false))
    return () => { live = false }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [classId, tier, age, protectionId, branch.code, dropoff])

  const sel = (value: string, onChange: (v: string) => void, opts: [string, string][], label: string) => <PillSelect size="xs" label={label} value={value} onChange={onChange} options={opts} />
  const fixed = (text: string) => <span className="tag tag-quiet" style={{ height: 'var(--h-xs)', padding: '0 12px', fontSize: 13, fontWeight: 600 }}>{text}</span>

  return (
    <section className="card sticky stack gap-12">
      <h2 className="h3">Try a booking</h2>
      <div className="row wrap gap-8">
        {sel(classId, (v) => setClassId(v as ClassId), [['compact', 'Compact'], ['midsize', 'Midsize'], ['suv', 'SUV'], ['premium', 'Premium'], ['convertible', 'Convertible']], 'Class')}
        {fixed(`${branch.code} → ${dropoff}`)}
        {fixed('Oct 16–20')}
        {sel(tier, (v) => setTier(v as LoyaltyTier), [['blue', 'Blue'], ['silver', 'Silver'], ['gold', 'Gold']], 'Tier')}
        {sel(String(age), (v) => setAge(Number(v)), [['22', 'Age 22'], ['35', 'Age 35']], 'Age')}
        {sel(protectionId, (v) => setProt(v as Protection['id']), [['basic', 'Basic'], ['standard', 'Standard'], ['full', 'Full cover']], 'Protection')}
        {fixed('GPS')}
      </div>
      <div>
        <ol style={{ listStyle: 'none', margin: 0, padding: 0 }}>
          <AnimatePresence initial={false}>
            {quote?.lines.map((l) => (
              <motion.li key={l.pluginId + l.label} layout="position" {...collapse}>
                <div className="money-row" style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) auto', gap: '0 12px', color: l.kind === 'skipped' ? 'var(--ink-3)' : undefined }}>
                  <span style={{ fontWeight: 600 }}>{l.label}</span>
                  <span className="amt">{l.kind === 'skipped' ? '—' : eur(l.runningTotal)}</span>
                  <span className="sub">{l.detail}</span>
                  <span className="sub tab" style={{ textAlign: 'right' }}>{l.kind === 'base' ? '' : signed(l.amount)}</span>
                </div>
              </motion.li>
            ))}
          </AnimatePresence>
        </ol>
        {!quote && <SkeletonRows n={6} />}
        <TotalRow label="Customer pays" value={quote?.total} stale={busy} />
      </div>
      <p className="fine">Uses the published pipeline on the server. Publish your edits to see them here.</p>
    </section>
  )
}
