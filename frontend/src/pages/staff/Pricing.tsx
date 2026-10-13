import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion, Reorder, useDragControls } from 'motion/react'
import { GripVertical, Plus, RotateCcw } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { ApiError } from '../../api/client'
import { getPlugins, getSeasons, savePlugins, saveSeasons, simulatePrice } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { Addon, ClassId, LoyaltyTier, PricingPlugin, Protection, Quote, SeasonBand } from '../../api/types'
import { useToast } from '../../components/toast'
import { AnimatedMoney, Button, Notice, Skeleton, Tag } from '../../components/ui'
import { eur, signed } from '../../lib/format'
import { spring, springFast } from '../../lib/motion'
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
  return { bg: `color-mix(in srgb, #d98a5c ${Math.round(10 + t * 50)}%, var(--gold-bg))`, fg: '#231f1a' }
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
    <div className="page stack gap-20" style={{ paddingTop: 12 }}>
      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <h1 className="h1">Pricing</h1>
          <p className="lede">Plug-ins run top to bottom. Drag to reorder, switch off to skip. {isManager ? 'Changes go live after you publish.' : 'You can try changes here; a manager publishes them.'}</p>
        </div>
        <div className="row gap-10">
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

      <div style={{ display: 'grid', gridTemplateColumns: '360px minmax(0,1fr) 340px', gap: 20, alignItems: 'start' }}>
        <motion.section className="inset" style={{ padding: 14, borderRadius: 20 }} animate={shake ? { x: [0, -8, 8, -4, 4, 0] } : {}} key={shake} transition={{ duration: 0.4 }}>
          <div className="row between" style={{ padding: '4px 6px 10px' }}>
            <span className="cap">Pipeline · all branches</span>
            <Button variant="ghost" size="sm" icon={<Plus size={15} />} onClick={() => toast('New plug-ins are registered by the backend team.')}>Add</Button>
          </div>
          {plugins.isLoading && <div className="stack gap-6">{[1, 2, 3, 4, 5, 6].map((i) => <Skeleton key={i} h={56} r={14} />)}</div>}
          <Reorder.Group axis="y" values={order} onReorder={setOrder} className="stack gap-6" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
            {order.map((p, i) => (
              <PluginRow key={p.id} p={p} index={order.filter((x, j) => j <= i && x.enabled).length} selected={p.id === 'season'} onToggle={() => setOrder((o) => o.map((x) => (x.id === p.id ? { ...x, enabled: !x.enabled } : x)))} />
            ))}
          </Reorder.Group>
        </motion.section>

        <section className="card">
          <div className="row between">
            <h2 className="h2" style={{ fontSize: 24 }}>Season calendar</h2>
            <Tag>× Multiplier</Tag>
          </div>
          <p className="ink2" style={{ margin: '6px 0 18px', fontSize: 14 }}>Multiplies the price by the band the pick-up date falls in. Dates outside every band use ×1.00.</p>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(12, minmax(0,1fr))', gap: 6 }} role="img" aria-label="Multiplier by month">
            {MONTHS.map((m, i) => {
              const s = shade(monthMult[i])
              return (
                <div key={m} className="stack gap-6" style={{ alignItems: 'center' }}>
                  <motion.div className="tab" animate={{ backgroundColor: s.bg, color: s.fg, height: 32 + (monthMult[i] - 0.8) * 60 }} transition={spring}
                    style={{ width: '100%', borderRadius: 8, display: 'grid', placeItems: 'center', fontSize: 12, fontWeight: 700, outline: i === 9 ? '2.5px solid var(--accent)' : 'none', outlineOffset: 2, alignSelf: 'end' }}>
                    ×{monthMult[i].toFixed(2)}
                  </motion.div>
                  <span className="muted" style={{ fontSize: 12 }}>{m}</span>
                </div>
              )
            })}
          </div>
          <table className="data" style={{ marginTop: 18 }}>
            <thead><tr><th>Band</th><th>Dates</th><th style={{ textAlign: 'right' }}>Multiplier</th></tr></thead>
            <tbody>
              {bands.map((b) => (
                <tr key={b.id}>
                  <td><strong>{b.name}</strong></td>
                  <td className="ink2">{fmtMd(b.start)} – {fmtMd(b.end)}</td>
                  <td style={{ textAlign: 'right' }}>
                    <label className="row gap-4" style={{ justifyContent: 'flex-end' }}>
                      <span className="sr-only">{b.name} multiplier</span>
                      <span className="muted">×</span>
                      <input type="number" step="0.05" min="0.5" max="2" value={b.multiplier} aria-invalid={!!fieldErr[b.id]}
                        onChange={(e) => setBands((bs) => bs.map((x) => (x.id === b.id ? { ...x, multiplier: Number(e.target.value) } : x)))}
                        className="tab" style={{ width: 76, height: 36, padding: '0 10px', borderRadius: 10, border: `1.5px solid ${fieldErr[b.id] ? 'var(--danger)' : 'var(--line)'}`, background: 'var(--surface)', fontWeight: 700, textAlign: 'right' }} />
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
      style={{ display: 'grid', gridTemplateColumns: '20px 26px minmax(0,1fr) auto', gap: 10, alignItems: 'center', padding: '12px 14px', borderRadius: 14, background: selected ? 'var(--accent-bg)' : 'var(--surface)', border: `1.5px solid ${selected ? 'var(--accent)' : 'transparent'}`, position: 'relative' }}>
      <span onPointerDown={(e) => controls.start(e)} style={{ cursor: 'grab', color: 'var(--ink-3)', touchAction: 'none', display: 'grid' }} aria-label={`Drag ${p.name}`}><GripVertical size={16} /></span>
      <motion.span layout className="tab" style={{ display: 'grid', placeItems: 'center', width: 26, height: 26, borderRadius: 8, background: 'var(--sand)', fontSize: 12, fontWeight: 700 }}>
        <AnimatePresence mode="popLayout" initial={false}>
          <motion.span key={p.enabled ? index : '–'} initial={{ y: -10, opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: 10, opacity: 0 }} transition={springFast}>{p.enabled ? index : '–'}</motion.span>
        </AnimatePresence>
      </motion.span>
      <motion.div animate={{ opacity: p.enabled ? 1 : 0.5 }} style={{ minWidth: 0 }}>
        <div className="row gap-8" style={{ fontSize: 14, fontWeight: 700 }}>{p.name}<span className="muted" style={{ fontSize: 11 }}>{KIND_LABEL[p.kind]}</span>{p.draft && <Tag tone="gold">Draft</Tag>}</div>
        <div className="ink2" style={{ fontSize: 12, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{p.summary}</div>
      </motion.div>
      <Switch on={p.enabled} onChange={onToggle} label={`${p.name} on`} />
    </Reorder.Item>
  )
}

function Switch({ on, onChange, label }: { on: boolean; onChange: () => void; label: string }) {
  return (
    <button role="switch" aria-checked={on} aria-label={label} onClick={onChange}
      style={{ width: 40, height: 24, borderRadius: 999, border: 0, padding: 2, cursor: 'pointer', background: on ? 'var(--accent)' : 'var(--line)', display: 'flex', justifyContent: on ? 'flex-end' : 'flex-start', transition: 'background-color 200ms ease' }}>
      <motion.span layout transition={{ type: 'spring', bounce: 0.3, duration: 0.35 }} style={{ width: 20, height: 20, borderRadius: '50%', background: '#fff', boxShadow: '0 1px 3px rgb(0 0 0 / .2)' }} />
    </button>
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

  const sel = (value: string, onChange: (v: string) => void, opts: [string, string][], label: string) => (
    <label className="tag tag-quiet" style={{ height: 30, paddingRight: 4 }}>
      <span className="sr-only">{label}</span>
      <select value={value} onChange={(e) => onChange(e.target.value)} style={{ border: 0, background: 'transparent', fontWeight: 700, fontSize: 12, outline: 0 }}>
        {opts.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
    </label>
  )

  return (
    <section className="card sticky" style={{ padding: 22 }}>
      <h2 className="h2" style={{ fontSize: 20 }}>Try a booking</h2>
      <div className="row wrap gap-6" style={{ marginTop: 12 }}>
        {sel(classId, (v) => setClassId(v as ClassId), [['compact', 'Compact'], ['midsize', 'Midsize'], ['suv', 'SUV'], ['premium', 'Premium'], ['convertible', 'Convertible']], 'Class')}
        <Tag>{branch.code} → {dropoff}</Tag>
        <Tag>Oct 16–20</Tag>
        {sel(tier, (v) => setTier(v as LoyaltyTier), [['blue', 'Blue'], ['silver', 'Silver'], ['gold', 'Gold']], 'Tier')}
        {sel(String(age), (v) => setAge(Number(v)), [['22', 'Age 22'], ['35', 'Age 35']], 'Age')}
        {sel(protectionId, (v) => setProt(v as Protection['id']), [['basic', 'Basic'], ['standard', 'Standard'], ['full', 'Full cover']], 'Protection')}
        <Tag>GPS</Tag>
      </div>
      <motion.ol style={{ listStyle: 'none', margin: '12px 0 0', padding: 0 }} animate={{ opacity: busy ? 0.6 : 1 }}>
        <AnimatePresence initial={false}>
          {quote?.lines.map((l) => (
            <motion.li key={l.pluginId + l.label} layout="position" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} transition={spring} style={{ overflow: 'hidden' }}>
              <div className="divider" style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) auto', gap: '2px 10px', padding: '10px 0' }}>
                <span style={{ fontSize: 14, fontWeight: 600, color: l.kind === 'skipped' ? 'var(--ink-3)' : 'var(--ink)' }}>{l.label}</span>
                <span className="tab" style={{ fontSize: 14, fontWeight: 700, color: l.kind === 'skipped' ? 'var(--ink-3)' : 'var(--ink)' }}>{l.kind === 'skipped' ? '—' : eur(l.runningTotal)}</span>
                <span className="muted" style={{ fontSize: 12 }}>{l.detail}</span>
                <span className="tab muted" style={{ fontSize: 12, textAlign: 'right' }}>{l.kind === 'base' ? '' : signed(l.amount)}</span>
              </div>
            </motion.li>
          ))}
        </AnimatePresence>
      </motion.ol>
      {!quote && <Skeleton h={260} r={12} />}
      <div className="total-row">
        <span style={{ fontSize: 15, fontWeight: 700 }}>Customer pays</span>
        {quote && <AnimatedMoney value={quote.total} className="total-amt" style={{ fontSize: 30 }} />}
      </div>
      <p className="muted" style={{ margin: '8px 0 0', fontSize: 12, lineHeight: 1.45 }}>Uses the published pipeline on the server. Publish your edits to see them here.</p>
    </section>
  )
}
