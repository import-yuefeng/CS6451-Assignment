import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { motion } from 'motion/react'
import { Check, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { changeVehicleStatus, getVehicle } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { VehicleDetail } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Notice, Sheet, Skeleton, STATUS_META, Tag } from '../../components/ui'
import { fadeUp, spring, stagger } from '../../lib/motion'

export default function VehiclePage() {
  const { unit = '' } = useParams()
  const qc = useQueryClient()
  const toast = useToast()
  const [retireOpen, setRetireOpen] = useState(false)
  const { data: v, isLoading, error } = useQuery({ queryKey: qk.vehicle(unit), queryFn: () => getVehicle(unit) })

  const change = useMutation({
    mutationFn: (status: 'available' | 'retired') => changeVehicleStatus(unit, { status }),
    onSuccess: (next) => {
      qc.setQueryData<VehicleDetail>(qk.vehicle(unit), (old) => old && { ...old, ...next, repair: next.status === 'available' ? undefined : old.repair })
      qc.invalidateQueries({ queryKey: qk.fleet })
      setRetireOpen(false)
      toast(`${unit} is now ${STATUS_META[next.status].label.toLowerCase()}`)
    },
    onError: (e) => toast((e as Error).message, 'error'),
  })

  if (isLoading) return <div className="page stack gap-20"><Skeleton w={320} h={40} /><Skeleton h={480} r={20} /></div>
  if (error || !v) return <div className="page"><Notice tone="red">{(error as Error)?.message ?? 'Not found'}</Notice></div>

  return (
    <div className="page stack gap-20" style={{ paddingTop: 8 }}>
      <nav className="row gap-8" style={{ fontSize: 14, fontWeight: 600 }} aria-label="Breadcrumb">
        <Link to="/staff/fleet" style={{ textDecoration: 'none' }}>Fleet</Link>
        <ChevronRight size={14} color="var(--ink-3)" />
        <span className="ink2">{v.unit}</span>
      </nav>
      <div className="row between wrap gap-16">
        <div className="row gap-14">
          <motion.h1 className="h1">{v.model} {v.year}</motion.h1>
          <motion.span key={v.status} initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ type: 'spring', bounce: 0.4, duration: 0.45 }}>
            <Tag tone={STATUS_META[v.status].tone}>{STATUS_META[v.status].label}</Tag>
          </motion.span>
        </div>
        <div className="row gap-10">
          {v.status !== 'retired' && <Button variant="danger" onClick={() => setRetireOpen(true)}>Retire car</Button>}
          {v.status === 'maintenance' && <Button icon={<Check size={16} strokeWidth={2.5} />} loading={change.isPending && change.variables === 'available'} onClick={() => change.mutate('available')}>Mark repaired</Button>}
        </div>
      </div>

      <motion.div style={{ display: 'grid', gridTemplateColumns: '380px minmax(0,1fr) 380px', gap: 20, alignItems: 'start' }} variants={stagger(0.07)} initial="hidden" animate="show">
        <motion.div variants={fadeUp} className="card" style={{ padding: 18 }}>
          <motion.img src={v.imageUrl} alt={v.model} style={{ width: '100%', height: 200, objectFit: 'cover', borderRadius: 14 }} />
          <dl style={{ margin: '18px 0 0', display: 'grid', gridTemplateColumns: '110px minmax(0,1fr)', gap: '10px 16px', fontSize: 14 }}>
            {[['Unit', v.unit], ['Plate', v.plate], ['VIN', v.vin], ['Class', v.className], ['Home spot', v.homeSpot], ['Odometer', `${v.odometer.toLocaleString('en-GB')} km`], ['Next service', v.nextService]].map(([k, val]) => (
              <div key={k} style={{ display: 'contents' }}><dt className="muted">{k}</dt><dd className="tab" style={{ margin: 0, fontWeight: 500 }}>{val}</dd></div>
            ))}
          </dl>
        </motion.div>

        <motion.div variants={fadeUp} className="card">
          {v.repair ? (
            <>
              <div className="row between">
                <h2 className="h2">Repair ticket {v.repair.id}</h2>
                <Tag tone="gold">Ready {v.repair.readyBy}</Tag>
              </div>
              <ol style={{ listStyle: 'none', margin: '18px 0 0', padding: 0 }}>
                {v.repair.steps.map((s, i) => (
                  <li key={s.label} style={{ display: 'grid', gridTemplateColumns: '28px minmax(0,1fr)', gap: 14, minHeight: 58 }}>
                    <div className="stack" style={{ alignItems: 'center' }}>
                      <motion.span initial={{ scale: 0.4, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ type: 'spring', bounce: 0.4, duration: 0.45, delay: 0.1 + i * 0.08 }}
                        style={{ display: 'grid', placeItems: 'center', width: 28, height: 28, borderRadius: '50%', boxSizing: 'border-box', background: s.state === 'done' ? 'var(--accent)' : 'var(--surface)', color: 'var(--on-accent)', border: s.state === 'current' ? '3px solid var(--danger)' : s.state === 'todo' ? '2px solid var(--line)' : 0 }}>
                        {s.state === 'done' && <Check size={14} strokeWidth={2.5} />}
                      </motion.span>
                      {i < v.repair!.steps.length - 1 && (
                        <span style={{ position: 'relative', flexGrow: 1, minHeight: 24, width: 2, background: 'var(--line)' }}>
                          <motion.span initial={{ scaleY: 0 }} animate={{ scaleY: s.state === 'done' ? 1 : 0 }} transition={{ ...spring, delay: 0.2 + i * 0.08 }} style={{ position: 'absolute', inset: 0, background: 'var(--accent)', transformOrigin: 'top' }} />
                        </span>
                      )}
                    </div>
                    <div style={{ paddingTop: 3 }}>
                      <div style={{ fontSize: 15, fontWeight: 700, color: s.state === 'current' ? 'var(--danger)' : s.state === 'todo' ? 'var(--ink-3)' : 'var(--ink)' }}>{s.label}</div>
                      <div className="muted small">{s.detail}</div>
                    </div>
                  </li>
                ))}
              </ol>
              <div className="inset" style={{ marginTop: 8, padding: 14, fontSize: 14, lineHeight: 1.5, color: 'var(--ink-2)' }}>{v.repair.note}</div>
            </>
          ) : (
            <>
              <h2 className="h2">Status</h2>
              <p className="ink2" style={{ lineHeight: 1.5 }}>{v.note}. No open repair tickets. To report a problem, drag the car to Maintenance on the fleet board.</p>
            </>
          )}
        </motion.div>

        <motion.div variants={fadeUp} className="card">
          <h2 className="h2">History</h2>
          <ul style={{ listStyle: 'none', margin: '8px 0 0', padding: 0 }}>
            {v.history.map((h) => (
              <li key={h.date + h.title} className="divider" style={{ display: 'grid', gridTemplateColumns: '76px minmax(0,1fr)', gap: 12, padding: '12px 0' }}>
                <span className="tab muted small">{h.date}</span>
                <div><div style={{ fontSize: 14, fontWeight: 600 }}>{h.title}</div><div className="ink2 small">{h.detail}</div></div>
              </li>
            ))}
          </ul>
        </motion.div>
      </motion.div>

      <Sheet open={retireOpen} onClose={() => setRetireOpen(false)} title="Retire this car?"
        footer={<><Button variant="secondary" onClick={() => setRetireOpen(false)}>Keep it</Button><div className="grow"><Button variant="danger" full loading={change.isPending} onClick={() => change.mutate('retired')}>Retire {v.unit}</Button></div></>}>
        <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>It disappears from the booking calendar for good. Its history stays for reporting. This can’t be undone from the app.</p>
      </Sheet>
    </div>
  )
}
