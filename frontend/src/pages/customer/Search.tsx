import { useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Calendar, Info, MapPin, Route, Search as SearchIcon } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { getAvailability } from '../../api/endpoints'
import { qk, useLocations } from '../../api/hooks'
import type { TripQuery } from '../../api/types'
import { Button, Field } from '../../components/ui'
import { fadeUp, spring, springFast, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'

export default function SearchPage() {
  const [draft, dispatch] = useDraft()
  const [trip, setTrip] = useState<TripQuery>(draft.trip)
  const [oneWay, setOneWay] = useState(draft.trip.dropoff !== draft.trip.pickup)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const locations = useLocations()
  const qc = useQueryClient()
  const nav = useNavigate()

  const set = (patch: Partial<TripQuery>) => {
    setTrip((t) => ({ ...t, ...patch }))
    setErrors((e) => {
      const n = { ...e }
      for (const k of Object.keys(patch)) delete n[k]
      return n
    })
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    const t = { ...trip, dropoff: oneWay ? trip.dropoff : trip.pickup }
    setBusy(true)
    try {
      // Ask the backend first so its validation errors land on the right field here.
      await qc.fetchQuery({ queryKey: qk.availability(t), queryFn: () => getAvailability(t) })
      dispatch({ type: 'trip', trip: t })
      nav('/cars')
    } catch (err) {
      if (err instanceof ApiError) setErrors({ ...err.fields, _: Object.keys(err.fields).length ? '' : err.message })
    } finally {
      setBusy(false)
    }
  }

  const locOptions = locations.data ?? []

  return (
    <div style={{ padding: '8px 40px 40px' }}>
      <section style={{ position: 'relative', minHeight: 'calc(100vh - 120px)', borderRadius: 'var(--r-panel)', overflow: 'hidden', display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
        <motion.img
          src="/cars/mustang.jpg"
          alt=""
          initial={{ scale: 1.08 }}
          animate={{ scale: 1 }}
          transition={{ duration: 1.6, ease: [0.16, 1, 0.3, 1] }}
          style={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover' }}
        />
        <div style={{ position: 'absolute', inset: 0, background: 'linear-gradient(180deg, rgb(20 17 12 / .55) 0%, rgb(20 17 12 / .05) 55%)' }} />

        <motion.div variants={stagger(0.08, 0.1)} initial="hidden" animate="show" style={{ position: 'relative', padding: '56px 56px 0', maxWidth: 760, color: '#fff' }}>
          <motion.h1 variants={fadeUp} className="display" style={{ fontSize: 'clamp(40px, 6vw, 72px)' }}>Where are you driving?</motion.h1>
          <motion.p variants={fadeUp} style={{ margin: '14px 0 0', fontSize: 18, lineHeight: 1.5, color: '#f4efe6' }}>
            You see the full price, taxes included, before you choose. Free cancellation up to 24 hours before pick-up.
          </motion.p>
        </motion.div>

        <motion.form
          onSubmit={submit}
          initial={{ opacity: 0, y: 40 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ ...spring, delay: 0.25 }}
          className="card stack gap-16"
          style={{ position: 'relative', margin: 40, borderRadius: 22, padding: 20 }}
          noValidate
        >
          <div className="row gap-12 wrap" style={{ alignItems: 'flex-start' }}>
            <SelectField label="Pick-up" icon={<MapPin size={17} />} value={trip.pickup} onChange={(v) => set({ pickup: v })} options={locOptions.map((l) => [l.code, `${l.code} · ${l.name}`])} error={errors.pickup} />
            <AnimatePresence initial={false}>
              {oneWay && (
                <motion.div key="ret" initial={{ opacity: 0, width: 0 }} animate={{ opacity: 1, width: 'auto' }} exit={{ opacity: 0, width: 0 }} transition={spring} style={{ flex: '1 1 0', minWidth: 0, overflow: 'hidden' }}>
                  <SelectField label="Return" icon={<Route size={17} />} value={trip.dropoff} onChange={(v) => set({ dropoff: v })} options={locOptions.map((l) => [l.code, `${l.code} · ${l.name}`])} error={errors.dropoff} />
                </motion.div>
              )}
            </AnimatePresence>
            <Field label="Pick-up date" type="datetime-local" icon={<Calendar size={17} />} value={trip.from} onChange={(e) => set({ from: e.target.value })} error={errors.from} style={{ flex: '0 0 230px' }} />
            <Field label="Return date" type="datetime-local" icon={<Calendar size={17} />} value={trip.to} onChange={(e) => set({ to: e.target.value })} error={errors.to} style={{ flex: '0 0 230px' }} />
            <div style={{ paddingTop: 22 }}>
              <Button type="submit" size="lg" loading={busy} icon={<SearchIcon size={17} strokeWidth={2.25} />}>Show cars</Button>
            </div>
          </div>
          <div className="row gap-24 wrap" style={{ fontSize: 14 }}>
            <label className="check" style={{ fontWeight: 600 }}>
              <input type="checkbox" checked={oneWay} onChange={(e) => { setOneWay(e.target.checked); if (e.target.checked && trip.dropoff === trip.pickup) set({ dropoff: trip.pickup === 'FRA' ? 'MUC' : 'FRA' }) }} />
              Return somewhere else
            </label>
            <AnimatePresence>
              {oneWay && (
                <motion.span className="row gap-6 ink2" initial={{ opacity: 0, x: -8 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -8 }} transition={springFast}>
                  <Info size={15} color="var(--ink-3)" />
                  One-way trips add a drop-off fee. You’ll see it on every car.
                </motion.span>
              )}
            </AnimatePresence>
            <label className="row gap-10" style={{ marginLeft: 'auto', fontWeight: 600 }}>
              Driver’s age
              <select value={trip.driverAge} onChange={(e) => set({ driverAge: Number(e.target.value) })} style={{ height: 36, padding: '0 12px', borderRadius: 999, border: '1.5px solid var(--line)', background: 'var(--surface)' }} aria-invalid={!!errors.driverAge}>
                {[21, 22, 23, 24, 25, 30].map((a) => <option key={a} value={a}>{a === 30 ? '30 or older' : a === 25 ? '25–29' : a}</option>)}
              </select>
            </label>
          </div>
          <AnimatePresence>
            {(errors.driverAge || errors._) && (
              <motion.div initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} className="field-error">{errors.driverAge || errors._}</motion.div>
            )}
          </AnimatePresence>
        </motion.form>
      </section>
    </div>
  )
}

function SelectField({ label, icon, value, onChange, options, error }: { label: string; icon: React.ReactNode; value: string; onChange: (v: string) => void; options: [string, string][]; error?: string }) {
  return (
    <div className="field" data-invalid={!!error}>
      <label className="field-label">
        {label}
        <div className="field-box" style={{ marginTop: 6 }}>
          {icon}
          <select value={value} onChange={(e) => onChange(e.target.value)} style={{ fontWeight: 500 }}>
            {options.length === 0 && <option value={value}>{value}</option>}
            {options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </select>
        </div>
      </label>
      {error && <span className="field-error">{error}</span>}
    </div>
  )
}
