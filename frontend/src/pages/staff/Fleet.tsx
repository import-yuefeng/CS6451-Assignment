import { useInfiniteQuery, useMutation, useQueryClient, type InfiniteData, type QueryClient } from '@tanstack/react-query'
import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { CarFront, Clock, GripVertical, MapPin, Plus, Search, Wrench, Zap } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { changeVehicleStatus, createVehicle, decodeVin, getFleet } from '../../api/endpoints'
import type { ClassId, FleetResponse, Vehicle, VehicleStatus, VinDecodeResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Field, Notice, Sheet, Skeleton, STATUS_META, Tag } from '../../components/ui'
import { spring } from '../../lib/motion'
import { useBranch } from '../../state/branch'

const COLUMNS: VehicleStatus[] = ['available', 'reserved', 'on_rent', 'maintenance']
const FIRST_PAGE = 4
const NEXT_PAGE = 8

type Pages = InfiniteData<FleetResponse, string | null>
const fleetKey = (branch: string, status?: VehicleStatus, search?: string) =>
  (status ? ['staff', 'fleet', branch, status, search ?? ''] : ['staff', 'fleet', branch]) as readonly unknown[]

/** Apply `fn` to every cached column of this branch (any search), returning the old data for rollback. */
function patchColumns(qc: QueryClient, branch: string, fn: (status: VehicleStatus, data: Pages) => Pages) {
  const snapshot = qc.getQueriesData<Pages>({ queryKey: fleetKey(branch) })
  for (const [key, data] of snapshot) if (data) qc.setQueryData<Pages>(key, fn(key[3] as VehicleStatus, data))
  return snapshot
}

function useDebounced<T>(value: T, ms: number) {
  const [v, setV] = useState(value)
  useEffect(() => {
    const t = window.setTimeout(() => setV(value), ms)
    return () => window.clearTimeout(t)
  }, [value, ms])
  return v
}

export default function FleetPage() {
  const qc = useQueryClient()
  const toast = useToast()
  const nav = useNavigate()
  const { branch } = useBranch()
  const [searchInput, setSearchInput] = useState('')
  const search = useDebounced(searchInput.trim(), 300)
  const [hoverCol, setHoverCol] = useState<VehicleStatus | null>(null)
  const [repairFor, setRepairFor] = useState<Vehicle | null>(null)
  const [reason, setReason] = useState('')
  const [addOpen, setAddOpen] = useState(false)
  const [justAdded, setJustAdded] = useState<string | null>(null)
  const colRefs = useRef<Partial<Record<VehicleStatus, HTMLElement | null>>>({})
  const dragging = useRef(false)

  const move = useMutation({
    mutationFn: ({ v, status, reason }: { v: Vehicle; status: VehicleStatus; reason?: string }) => changeVehicleStatus(v.unit, { status, reason }),
    onMutate: async ({ v, status }) => {
      await qc.cancelQueries({ queryKey: fleetKey(branch.code) })
      // Optimistic: the card flies to its new column now; the server can still say no.
      const snapshot = patchColumns(qc, branch.code, (col, data) => ({
        ...data,
        pages: data.pages.map((p, i) => {
          const counts = { ...p.counts, [v.status]: p.counts[v.status] - 1, [status]: p.counts[status] + 1 }
          if (col === v.status) return { ...p, counts, total: p.total - 1, vehicles: p.vehicles.filter((x) => x.unit !== v.unit) }
          if (col === status) return { ...p, counts, total: p.total + 1, vehicles: i === 0 ? [{ ...v, status }, ...p.vehicles] : p.vehicles }
          return { ...p, counts }
        }),
      }))
      return { snapshot }
    },
    onError: (e, _v, ctx) => {
      ctx?.snapshot.forEach(([key, data]) => qc.setQueryData(key, data))
      toast((e as Error).message, 'error')
    },
    onSuccess: (v) => {
      patchColumns(qc, branch.code, (_col, data) => ({ ...data, pages: data.pages.map((p) => ({ ...p, vehicles: p.vehicles.map((x) => (x.unit === v.unit ? v : x)) })) }))
      toast(`${v.unit} moved to ${STATUS_META[v.status].label}`)
      setRepairFor(null)
      setReason('')
    },
  })

  const columnAt = (x: number, y: number) =>
    COLUMNS.find((c) => {
      const r = colRefs.current[c]?.getBoundingClientRect()
      return r && x >= r.left && x <= r.right && y >= r.top - 40 && y <= r.bottom + 400
    }) ?? null

  const drop = (v: Vehicle, x: number, y: number) => {
    const target = columnAt(x, y)
    setHoverCol(null)
    if (!target || target === v.status) return
    if (target === 'maintenance') {
      setRepairFor(v)
      return
    }
    move.mutate({ v, status: target })
  }

  const card = {
    highlight: justAdded,
    onDragStart: () => { dragging.current = true },
    onDrag: (x: number, y: number) => setHoverCol(columnAt(x, y)),
    onDrop: (v: Vehicle, x: number, y: number) => { drop(v, x, y); window.setTimeout(() => { dragging.current = false }, 50) },
    onOpen: (v: Vehicle) => !dragging.current && nav(`/staff/fleet/${v.unit}`),
  }

  return (
    <div className="page stack gap-20" style={{ paddingTop: 12 }}>
      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <h1 className="h1">Fleet at {branch.code}</h1>
          <p className="lede">Drag a car between columns to change its status. Moving it to Maintenance opens a repair ticket.</p>
        </div>
        <div className="row gap-10">
          <label className="field-box" style={{ width: 260, borderRadius: 999, height: 44 }}>
            <Search size={16} />
            <input type="search" placeholder="Find a car or plate" aria-label="Search fleet" value={searchInput} onChange={(e) => setSearchInput(e.target.value)} />
          </label>
          <Button icon={<Plus size={16} strokeWidth={2.25} />} onClick={() => setAddOpen(true)}>Add a car</Button>
        </div>
      </div>

      <LayoutGroup>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0,1fr))', gap: 16, alignItems: 'start' }}>
          {COLUMNS.map((col) => (
            <FleetColumn key={col} status={col} branch={branch.code} search={search} hot={hoverCol === col} setRef={(el) => { colRefs.current[col] = el }} card={card} />
          ))}
        </div>
      </LayoutGroup>

      <Sheet open={!!repairFor} onClose={() => setRepairFor(null)} title="Open a repair ticket"
        footer={<><Button variant="secondary" onClick={() => setRepairFor(null)}>Cancel</Button><div className="grow"><Button full loading={move.isPending} icon={<Wrench size={16} />} onClick={() => repairFor && move.mutate({ v: repairFor, status: 'maintenance', reason })}>Move to Maintenance</Button></div></>}>
        {repairFor && (
          <>
            <div className="row gap-12 inset" style={{ padding: 14 }}>
              <img src={repairFor.imageUrl} alt="" style={{ width: 72, height: 50, objectFit: 'cover', borderRadius: 10 }} />
              <div><div style={{ fontWeight: 700 }}>{repairFor.model}</div><div className="muted small">{repairFor.unit} · {repairFor.plate}</div></div>
            </div>
            <Field label="What needs fixing?" placeholder="e.g. Brake pads worn" value={reason} onChange={(e) => setReason(e.target.value)} autoFocus error={move.error instanceof ApiError ? move.error.fields.reason : undefined} hint="The shop sees this. Open bookings for this car are moved automatically." />
          </>
        )}
      </Sheet>

      <AddCarSheet open={addOpen} branch={branch.code} onClose={() => setAddOpen(false)} onAdded={(v) => {
        qc.invalidateQueries({ queryKey: fleetKey(branch.code) })
        setJustAdded(v.unit)
        toast(`${v.unit} added to ${STATUS_META[v.status].label}`)
        window.setTimeout(() => setJustAdded(null), 2400)
      }} />
    </div>
  )
}

type CardHandlers = {
  highlight: string | null
  onDragStart: () => void
  onDrag: (x: number, y: number) => void
  onDrop: (v: Vehicle, x: number, y: number) => void
  onOpen: (v: Vehicle) => void
}

/** One status column. Fetches its own pages: 4 cars first, then 8 more per "Show more". */
function FleetColumn({ status, branch, search, hot, setRef, card }: { status: VehicleStatus; branch: string; search: string; hot: boolean; setRef: (el: HTMLElement | null) => void; card: CardHandlers }) {
  const qc = useQueryClient()
  const key = fleetKey(branch, status, search)
  const q = useInfiniteQuery({
    queryKey: key,
    queryFn: ({ pageParam }) => getFleet({ location: branch, status, search, cursor: pageParam, limit: pageParam ? NEXT_PAGE : FIRST_PAGE }),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
  })
  const first = q.data?.pages[0]
  const vehicles = q.data?.pages.flatMap((p) => p.vehicles) ?? []
  const remaining = first ? first.total - vehicles.length : 0
  const collapse = () => qc.setQueryData<Pages>(key, (d) => d && { pages: d.pages.slice(0, 1), pageParams: d.pageParams.slice(0, 1) })

  return (
    <motion.section
      ref={setRef}
      aria-label={STATUS_META[status].label}
      animate={{ backgroundColor: hot ? 'var(--accent-bg)' : status === 'maintenance' ? 'var(--danger-bg)' : 'var(--sand)', scale: hot ? 1.01 : 1 }}
      transition={spring}
      className="stack gap-12"
      style={{ padding: 14, borderRadius: 18, minWidth: 0, outline: hot ? '2px dashed var(--accent)' : '2px dashed transparent', outlineOffset: -2 }}
    >
      <div className="row between" style={{ padding: '2px 4px' }}>
        <Tag tone={STATUS_META[status].tone}>{STATUS_META[status].label}</Tag>
        <AnimatePresence mode="popLayout" initial={false}>
          <motion.span key={first?.counts[status] ?? '–'} className="tab" initial={{ y: -12, opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: 12, opacity: 0 }} transition={spring} style={{ fontFamily: 'var(--display)', fontSize: 22, fontWeight: 800 }}>
            {first?.counts[status] ?? '–'}
          </motion.span>
        </AnimatePresence>
      </div>
      {q.isLoading && [1, 2, 3].map((i) => <Skeleton key={i} h={186} r={14} />)}
      {q.error && <Notice tone="red">{(q.error as Error).message}</Notice>}
      {first && vehicles.length === 0 && (
        <div className="stack gap-6" style={{ alignItems: 'center', padding: '24px 8px', color: 'var(--ink-3)', fontSize: 13, textAlign: 'center' }}>
          <CarFront size={22} strokeWidth={1.5} />
          {search ? 'No matches here' : 'No cars right now'}
        </div>
      )}
      <AnimatePresence initial={false}>
        {vehicles.map((v, i) => (
          <VehicleCard key={v.unit} v={v} index={i} highlight={card.highlight === v.unit} onDragStart={card.onDragStart} onDrag={card.onDrag} onDrop={(x, y) => card.onDrop(v, x, y)} onOpen={() => card.onOpen(v)} />
        ))}
      </AnimatePresence>
      {remaining > 0 ? (
        <Button variant="secondary" size="sm" full loading={q.isFetchingNextPage} onClick={() => q.fetchNextPage()} style={{ borderStyle: 'dashed', background: 'transparent' }}>
          Show {Math.min(remaining, NEXT_PAGE)} more{remaining > NEXT_PAGE && <span className="muted">{` · ${remaining} left`}</span>}
        </Button>
      ) : (q.data?.pages.length ?? 0) > 1 ? (
        <Button variant="secondary" size="sm" full onClick={collapse} style={{ borderStyle: 'dashed', background: 'transparent' }}>Show fewer</Button>
      ) : null}
    </motion.section>
  )
}

function VehicleCard({ v, index, highlight, onDragStart, onDrag, onDrop, onOpen }: { v: Vehicle; index: number; highlight: boolean; onDragStart: () => void; onDrag: (x: number, y: number) => void; onDrop: (x: number, y: number) => void; onOpen: () => void }) {
  const draggable = v.status !== 'retired'
  const NoteIcon = v.status === 'maintenance' ? Wrench : v.status === 'available' ? MapPin : Clock
  return (
    <motion.article
      layout
      layoutId={v.unit}
      initial={{ opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0, boxShadow: highlight ? '0 0 0 3px var(--accent), var(--shadow-lift)' : 'var(--shadow)' }}
      exit={{ opacity: 0, scale: 0.9 }}
      transition={{ ...spring, delay: Math.min(index, 6) * 0.03 }}
      drag={draggable}
      dragSnapToOrigin
      dragElastic={0.9}
      dragTransition={{ bounceStiffness: 420, bounceDamping: 32 }}
      whileDrag={{ scale: 1.04, rotate: 1.5, zIndex: 30, boxShadow: 'var(--shadow-lift)', cursor: 'grabbing' }}
      whileHover={{ y: -2 }}
      onDragStart={onDragStart}
      onDrag={(e) => { const p = e as PointerEvent; onDrag(p.clientX, p.clientY) }}
      onDragEnd={(e) => { const p = e as PointerEvent; onDrop(p.clientX, p.clientY) }}
      onClick={onOpen}
      tabIndex={0}
      onKeyDown={(e) => e.key === 'Enter' && onOpen()}
      aria-label={`${v.model}, ${v.unit}`}
      className="stack"
      style={{ position: 'relative', borderRadius: 14, background: 'var(--surface)', overflow: 'hidden', cursor: draggable ? 'grab' : 'pointer', touchAction: 'none' }}
    >
      <img src={v.imageUrl} alt="" draggable={false} style={{ width: '100%', height: 96, objectFit: 'cover', pointerEvents: 'none' }} />
      <span style={{ position: 'absolute', top: 8, right: 8, width: 26, height: 26, borderRadius: 8, background: 'rgb(255 255 255 / .82)', display: 'grid', placeItems: 'center', color: '#564e44' }} aria-hidden><GripVertical size={15} /></span>
      <div className="stack gap-6" style={{ padding: '12px 14px' }}>
        <div className="row between gap-8">
          <span className="row gap-4" style={{ fontSize: 15, fontWeight: 700, whiteSpace: 'nowrap' }}>{v.model}{v.electric && <Zap size={13} color="var(--gold)" />}</span>
          <span className="muted" style={{ fontSize: 12, fontWeight: 600, whiteSpace: 'nowrap' }}>{v.className}</span>
        </div>
        <div className="tab muted" style={{ fontSize: 12 }}>{v.unit} · {v.plate}</div>
        <div className="row gap-6" style={{ fontSize: 13, color: v.status === 'maintenance' ? 'var(--danger)' : 'var(--ink-2)' }}><NoteIcon size={14} />{v.note}</div>
      </div>
    </motion.article>
  )
}

function AddCarSheet({ open, branch, onClose, onAdded }: { open: boolean; branch: string; onClose: () => void; onAdded: (v: Vehicle) => void }) {
  const [vin, setVin] = useState('')
  const [decoded, setDecoded] = useState<VinDecodeResponse | null>(null)
  const [vinError, setVinError] = useState<string>()
  const [form, setForm] = useState({ classId: 'suv' as ClassId, plate: '', homeSpot: 'Lot B · Bay 21', odometer: '18', availableImmediately: false })
  const [errors, setErrors] = useState<Record<string, string>>({})

  useEffect(() => {
    setDecoded(null)
    setVinError(undefined)
    if (vin.length !== 17) return
    const t = window.setTimeout(() => {
      decodeVin(vin)
        .then((d) => { setDecoded(d); setForm((f) => ({ ...f, classId: d.suggestedClassId })) })
        .catch((e) => setVinError(e instanceof ApiError ? e.fields.vin ?? e.message : 'Could not decode'))
    }, 250)
    return () => window.clearTimeout(t)
  }, [vin])

  const create = useMutation({
    mutationFn: () => createVehicle({ location: branch, vin, classId: form.classId, plate: form.plate, homeSpot: form.homeSpot, odometer: Number(form.odometer), availableImmediately: form.availableImmediately }),
    onMutate: () => setErrors({}),
    onSuccess: (v) => {
      onAdded(v)
      onClose()
      setVin('')
      setForm((f) => ({ ...f, plate: '' }))
    },
    onError: (e) => e instanceof ApiError && setErrors(e.fields),
  })

  return (
    <Sheet open={open} onClose={onClose} title={`Add a car to ${branch}`}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><div className="grow"><Button full loading={create.isPending} icon={<Plus size={16} />} onClick={() => create.mutate()}>Add car</Button></div></>}>
      <Field label="VIN" icon={<Search size={17} />} value={vin} maxLength={17} onChange={(e) => setVin(e.target.value.toUpperCase().replace(/\s/g, ''))} error={vinError || errors.vin} hint={vin.length < 17 ? `${17 - vin.length} characters to go · try JTMEWRFV5SD041187` : 'Looking it up…'} />
      <AnimatePresence>
        {decoded && (
          <motion.div className="row gap-12" initial={{ opacity: 0, height: 0, scale: 0.97 }} animate={{ opacity: 1, height: 'auto', scale: 1 }} exit={{ opacity: 0, height: 0 }} transition={spring} style={{ overflow: 'hidden', background: 'var(--accent-bg)', borderRadius: 14 }}>
            <div className="row gap-12" style={{ padding: 14 }}>
              <img src={decoded.imageUrl} alt="" style={{ width: 72, height: 50, objectFit: 'cover', borderRadius: 10 }} />
              <div>
                <div style={{ fontWeight: 700 }}>{decoded.year} {decoded.model}</div>
                <div style={{ fontSize: 13, color: 'var(--accent)' }}>Suggested class SUV · {decoded.seats} seats · {decoded.bags} bags</div>
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
      <div className="row-fields">
        <div className="field">
          <label className="field-label">Class
            <div className="field-box" style={{ marginTop: 6 }}>
              <select value={form.classId} onChange={(e) => setForm({ ...form, classId: e.target.value as ClassId })}>
                {['compact', 'midsize', 'suv', 'premium', 'minivan', 'convertible'].map((c) => <option key={c} value={c}>{c === 'suv' ? 'SUV' : c[0].toUpperCase() + c.slice(1)}</option>)}
              </select>
            </div>
          </label>
        </div>
        <Field label="Plate" value={form.plate} onChange={(e) => setForm({ ...form, plate: e.target.value })} error={errors.plate} placeholder="F-LT 662" />
      </div>
      <div className="row-fields">
        <Field label="Home spot" icon={<MapPin size={17} />} value={form.homeSpot} onChange={(e) => setForm({ ...form, homeSpot: e.target.value })} />
        <Field label="Odometer (km)" inputMode="numeric" value={form.odometer} onChange={(e) => setForm({ ...form, odometer: e.target.value })} />
      </div>
      <fieldset className="stack gap-8" style={{ border: 0, margin: 0, padding: 0 }}>
        <legend className="field-label" style={{ marginBottom: 8 }}>When can customers book it?</legend>
        {[
          [true, 'Right away', 'Goes to Available as soon as you save.'],
          [false, 'After the intake inspection', 'Opens a checklist for the lot team first.'],
        ].map(([val, t, d]) => (
          <label key={String(val)} className="check" style={{ padding: 14, borderRadius: 14, background: 'var(--surface)', border: `1.5px solid ${form.availableImmediately === val ? 'var(--accent)' : 'var(--line)'}`, alignItems: 'flex-start', transition: 'border-color 200ms' }}>
            <input type="radio" name="avail" checked={form.availableImmediately === val} onChange={() => setForm({ ...form, availableImmediately: val as boolean })} style={{ marginTop: 2 }} />
            <span><span style={{ display: 'block', fontSize: 15, fontWeight: 700 }}>{t}</span><span className="ink2 small">{d}</span></span>
          </label>
        ))}
      </fieldset>
      {create.error && !Object.keys(errors).length && <Notice tone="red">{(create.error as Error).message}</Notice>}
    </Sheet>
  )
}

