import { useQueryClient } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Calendar, Info, MapPin, Route, Search as SearchIcon } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { getAvailability } from '../../api/endpoints'
import { qk, useLocations } from '../../api/hooks'
import type { TripQuery } from '../../api/types'
import { Button, Field, PillSelect, SelectField } from '../../components/ui'
import { collapse, fadeUp, spring, springFast, stagger } from '../../lib/motion'
import { useDraft } from '../../state/draft'

const AGES = [21, 22, 23, 24, 25, 30]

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
    <div className="page" style={{ paddingTop: 8, paddingBottom: 40 }}>
      <section style={{ position: 'relative', minHeight: 'calc(100vh - 120px)', borderRadius: 'var(--r-panel)', overflow: 'hidden', display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: 40 }}>
        <motion.img
          src="/cars/mustang.jpg"
          alt=""
          initial={{ scale: 1.06 }}
          animate={{ scale: 1 }}
          transition={{ duration: 1.4, ease: [0.16, 1, 0.3, 1] }}
          style={{ position: 'absolute', inset: 0, width: '100%', height: '100%', objectFit: 'cover' }}
        />
        <div style={{ position: 'absolute', inset: 0, background: 'linear-gradient(180deg, rgb(20 17 12 / .55) 0%, rgb(20 17 12 / .05) 55%)' }} />

        <motion.div variants={stagger(0.05)} initial="hidden" animate="show" style={{ position: 'relative', padding: 'clamp(24px, 4vw, 56px) clamp(20px, 4vw, 56px) 0', maxWidth: 760, color: '#fff' }}>
          <motion.h1 variants={fadeUp} className="display" style={{ fontSize: 'clamp(40px, 6vw, 72px)' }}>Where are you driving?</motion.h1>
          <motion.p variants={fadeUp} style={{ margin: '16px 0 0', fontSize: 18, lineHeight: 1.5, color: '#f4efe6' }}>
            You see the full price, taxes included, before you choose. Free cancellation up to 24 hours before pick-up.
          </motion.p>
        </motion.div>

        <motion.form
          onSubmit={submit}
          initial={{ opacity: 0, y: 24 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ ...spring, delay: 0.15 }}
          className="card stack gap-16"
          style={{ position: 'relative', margin: 'clamp(12px, 3vw, 40px)', padding: 20 }}
          noValidate
        >
          <div className="row gap-12 wrap top">
            <SelectField label="Pick-up" icon={<MapPin size={18} />} value={trip.pickup} onChange={(v) => set({ pickup: v })} options={locOptions.map((l) => [l.code, `${l.code} · ${l.name}`])} error={errors.pickup} style={{ flex: '1 1 200px' }} />
            <AnimatePresence initial={false}>
              {oneWay && (
                <motion.div key="ret" initial={{ opacity: 0, width: 0 }} animate={{ opacity: 1, width: 'auto' }} exit={{ opacity: 0, width: 0 }} transition={spring} style={{ flex: '1 1 200px', minWidth: 0 }}>
                  <SelectField label="Return" icon={<Route size={18} />} value={trip.dropoff} onChange={(v) => set({ dropoff: v })} options={locOptions.map((l) => [l.code, `${l.code} · ${l.name}`])} error={errors.dropoff} />
                </motion.div>
              )}
            </AnimatePresence>
            <Field label="Pick-up date" type="datetime-local" icon={<Calendar size={18} />} value={trip.from} onChange={(e) => set({ from: e.target.value })} error={errors.from} style={{ flex: '1 1 230px' }} />
            <Field label="Return date" type="datetime-local" icon={<Calendar size={18} />} value={trip.to} onChange={(e) => set({ to: e.target.value })} error={errors.to} style={{ flex: '1 1 230px' }} />
            {/* 24px = the label row above each field, so the button lines up with the boxes. */}
            <div style={{ paddingTop: 24 }}>
              <Button type="submit" loading={busy} icon={<SearchIcon size={18} strokeWidth={2} />}>Show cars</Button>
            </div>
          </div>
          <div className="row gap-24 wrap" style={{ fontSize: 14, minHeight: 'var(--h-sm)' }}>
            <label className="check" style={{ fontWeight: 600 }}>
              <input type="checkbox" checked={oneWay} onChange={(e) => { setOneWay(e.target.checked); if (e.target.checked && trip.dropoff === trip.pickup) { const other = locOptions.find((l) => l.code !== trip.pickup); if (other) set({ dropoff: other.code }) } }} />
              Return somewhere else
            </label>
            <AnimatePresence>
              {oneWay && (
                <motion.span className="row gap-8 ink2" initial={{ opacity: 0, x: -8 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -8 }} transition={springFast}>
                  <Info size={16} color="var(--ink-3)" />
                  One-way trips add a drop-off fee. You’ll see it on every car.
                </motion.span>
              )}
            </AnimatePresence>
            <div className="row gap-12" style={{ marginLeft: 'auto', fontWeight: 600 }}>
              <span aria-hidden>Driver’s age</span>
              <PillSelect label="Driver’s age" value={String(trip.driverAge)} onChange={(v) => set({ driverAge: Number(v) })} options={AGES.map((a) => [String(a), a === 30 ? '30 or older' : a === 25 ? '25–29' : String(a)])} invalid={!!errors.driverAge} />
            </div>
          </div>
          <AnimatePresence>
            {(errors.driverAge || errors._) && <motion.div {...collapse} className="field-error">{errors.driverAge || errors._}</motion.div>}
          </AnimatePresence>
        </motion.form>
      </section>
    </div>
  )
}
