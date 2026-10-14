import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { motion } from 'motion/react'
import { Check, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { changeVehicleStatus, getVehicle } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { VehicleDetail } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Img, LiveTag, Notice, Sheet, Skeleton, STATUS_META, StepDot, StepLine, Tag } from '../../components/ui'
import { fadeUp, stagger } from '../../lib/motion'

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

  if (isLoading) return <div className="page stack gap-20"><Skeleton w={320} h={40} /><Skeleton h={480} r="var(--r-card)" /></div>
  if (error || !v) return <div className="page"><Notice tone="red">{(error as Error)?.message ?? 'Not found'}</Notice></div>

  return (
    <div className="page stack gap-20">
      <nav className="crumbs" aria-label="Breadcrumb">
        <Link to="/staff/fleet" className="link">Fleet</Link>
        <ChevronRight size={14} color="var(--ink-3)" />
        <span className="ink2">{v.unit}</span>
      </nav>
      <div className="page-head" style={{ alignItems: 'center' }}>
        <div className="row gap-12 wrap">
          <h1 className="h1">{v.model} {v.year}</h1>
          <LiveTag id={v.status} tone={STATUS_META[v.status].tone}>{STATUS_META[v.status].label}</LiveTag>
        </div>
        <div className="row gap-12">
          {v.status !== 'retired' && <Button variant="danger" onClick={() => setRetireOpen(true)}>Retire car</Button>}
          {v.status === 'maintenance' && <Button icon={<Check size={16} strokeWidth={2.5} />} loading={change.isPending && change.variables === 'available'} onClick={() => change.mutate('available')}>Mark repaired</Button>}
        </div>
      </div>

      <motion.div className="trio-wide" variants={stagger()} initial="hidden" animate="show">
        <motion.div variants={fadeUp} className="card stack gap-16">
          <Img src={v.imageUrl} alt={v.model} style={{ width: '100%', height: 200, objectFit: 'cover', borderRadius: 'var(--r-field)' }} />
          <dl className="defs">
            {[['Unit', v.unit], ['Plate', v.plate], ['VIN', v.vin], ['Class', v.className], ['Home spot', v.homeSpot], ['Odometer', `${v.odometer.toLocaleString('en-GB')} km`], ['Next service', v.nextService]].map(([k, val]) => (
              <div key={k} style={{ display: 'contents' }}><dt>{k}</dt><dd className="tab" style={{ fontWeight: 500, overflowWrap: 'anywhere' }}>{val}</dd></div>
            ))}
          </dl>
        </motion.div>

        <motion.div variants={fadeUp} className="card stack gap-16">
          {v.repair ? (
            <>
              <div className="row between gap-12">
                <h2 className="h2">Repair ticket {v.repair.id}</h2>
                <Tag tone="gold">Ready {v.repair.readyBy}</Tag>
              </div>
              <ol style={{ listStyle: 'none', margin: 0, padding: 0 }}>
                {v.repair.steps.map((s, i) => (
                  <li key={s.label} style={{ display: 'grid', gridTemplateColumns: '28px minmax(0,1fr)', gap: 12, minHeight: 60 }}>
                    <div className="stack" style={{ alignItems: 'center' }}>
                      <StepDot state={s.state} tone="danger" delay={0.1 + i * 0.08} />
                      {i < v.repair!.steps.length - 1 && <StepLine vertical filled={s.state === 'done'} delay={0.2 + i * 0.08} />}
                    </div>
                    <div style={{ paddingTop: 4 }}>
                      <div className="title" style={{ color: s.state === 'current' ? 'var(--danger)' : s.state === 'todo' ? 'var(--ink-3)' : undefined }}>{s.label}</div>
                      <div className="detail muted">{s.detail}</div>
                    </div>
                  </li>
                ))}
              </ol>
              <div className="inset body">{v.repair.note}</div>
            </>
          ) : (
            <>
              <h2 className="h2">Status</h2>
              <p className="body">{v.note}. No open repair tickets. To report a problem, drag the car to Maintenance on the fleet board.</p>
            </>
          )}
        </motion.div>

        <motion.div variants={fadeUp} className="card stack gap-8">
          <h2 className="h2">History</h2>
          <ul className="list">
            {v.history.map((h) => (
              <li key={h.date + h.title} style={{ display: 'grid', gridTemplateColumns: '76px minmax(0,1fr)', gap: 12 }}>
                <span className="tab detail muted">{h.date}</span>
                <div><div className="title" style={{ fontSize: 14 }}>{h.title}</div><div className="detail">{h.detail}</div></div>
              </li>
            ))}
          </ul>
        </motion.div>
      </motion.div>

      <Sheet open={retireOpen} onClose={() => setRetireOpen(false)} title="Retire this car?"
        footer={<><Button variant="secondary" onClick={() => setRetireOpen(false)}>Keep it</Button><div className="grow"><Button variant="danger" full loading={change.isPending} onClick={() => change.mutate('retired')}>Retire {v.unit}</Button></div></>}>
        <p className="body">It disappears from the booking calendar for good. Its history stays for reporting. This can’t be undone from the app.</p>
      </Sheet>
    </div>
  )
}
