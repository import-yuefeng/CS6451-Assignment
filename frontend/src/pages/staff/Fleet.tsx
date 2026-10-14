import { useInfiniteQuery, useMutation, useQueryClient, type InfiniteData, type QueryClient } from '@tanstack/react-query'
import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { CarFront, Clock, GripVertical, MapPin, Plus, Search, Wrench, Zap } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { changeVehicleStatus, createVehicle, decodeVin, getFleet } from '../../api/endpoints'
import type { ClassId, FleetResponse, Vehicle, VehicleStatus, VinDecodeResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, ChoiceCard, Field, Img, Notice, RadioGroup, SearchBox, SelectField, Sheet, Skeleton, STATUS_META, Tag } from '../../components/ui'
import { classLabel } from '../../lib/format'
import { useDebounced } from '../../lib/hooks'
import { collapse, hoverLift, rowDelay, spring, swap } from '../../lib/motion'
import { useBranch } from '../../state/branch'

const COLUMNS: VehicleStatus[] = ['available', 'reserved', 'on_rent', 'maintenance']
const CLASS_IDS: ClassId[] = ['compact', 'midsize', 'suv', 'premium', 'minivan', 'convertible']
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
    <div className="page stack gap-20">
      <div className="page-head">
        <div>
          <h1 className="h1">Fleet at {branch.code}</h1>
          <p className="lede">Drag a car between columns to change its status. Moving it to Maintenance opens a repair ticket.</p>
        </div>
        <div className="row gap-12 wrap">
          <SearchBox label="Search fleet" placeholder="Find a car or plate" icon={<Search size={16} />} value={searchInput} onChange={setSearchInput} />
          <Button size="sm" icon={<Plus size={16} strokeWidth={2} />} onClick={() => setAddOpen(true)}>Add a car</Button>
        </div>
      </div>

      <LayoutGroup>
        <div className="board">
          {COLUMNS.map((col) => (
            <FleetColumn key={col} status={col} branch={branch.code} search={search} hot={hoverCol === col} setRef={(el) => { colRefs.current[col] = el }} card={card} />
          ))}
        </div>
      </LayoutGroup>

      <Sheet open={!!repairFor} onClose={() => setRepairFor(null)} title="Open a repair ticket"
        footer={<><Button variant="secondary" onClick={() => setRepairFor(null)}>Cancel</Button><div className="grow"><Button full loading={move.isPending} icon={<Wrench size={16} />} onClick={() => repairFor && move.mutate({ v: repairFor, status: 'maintenance', reason })}>Move to Maintenance</Button></div></>}>
        {repairFor && (
          <>
            <div className="row gap-12 inset">
              <Img src={repairFor.imageUrl} className="thumb" />
              <div><div className="title">{repairFor.model}</div><div className="detail muted">{repairFor.unit} · {repairFor.plate}</div></div>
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
  const showFewer = () => qc.setQueryData<Pages>(key, (d) => d && { pages: d.pages.slice(0, 1), pageParams: d.pageParams.slice(0, 1) })

  return (
    <motion.section
      ref={setRef}
      aria-label={STATUS_META[status].label}
      animate={{ backgroundColor: hot ? 'var(--accent-bg)' : status === 'maintenance' ? 'var(--danger-bg)' : 'var(--sand)', scale: hot ? 1.01 : 1 }}
      transition={spring}
      className="stack gap-12"
      style={{ padding: 12, borderRadius: 'var(--r-card)', minWidth: 0, outline: hot ? '2px dashed var(--accent)' : '2px dashed transparent', outlineOffset: -2 }}
    >
      <div className="row between" style={{ padding: '4px 4px 0' }}>
        <Tag tone={STATUS_META[status].tone}>{STATUS_META[status].label}</Tag>
        <AnimatePresence mode="popLayout" initial={false}>
          <motion.span key={first?.counts[status] ?? '–'} className="figure" {...swap}>
            {first?.counts[status] ?? '–'}
          </motion.span>
        </AnimatePresence>
      </div>
      {q.isLoading && [1, 2, 3].map((i) => <Skeleton key={i} h={186} r="var(--r-tile)" />)}
      {q.error && <Notice tone="red">{(q.error as Error).message}</Notice>}
      {first && vehicles.length === 0 && (
        <div className="stack gap-8 detail muted" style={{ alignItems: 'center', padding: '24px 8px', textAlign: 'center' }}>
          <CarFront size={24} strokeWidth={1.5} />
          {search ? 'No matches here' : 'No cars right now'}
        </div>
      )}
      <AnimatePresence initial={false}>
        {vehicles.map((v, i) => (
          <VehicleCard key={v.unit} v={v} index={i} highlight={card.highlight === v.unit} onDragStart={card.onDragStart} onDrag={card.onDrag} onDrop={(x, y) => card.onDrop(v, x, y)} onOpen={() => card.onOpen(v)} />
        ))}
      </AnimatePresence>
      {remaining > 0 ? (
        <Button variant="secondary" size="sm" full dashed loading={q.isFetchingNextPage} onClick={() => q.fetchNextPage()}>
          Show {Math.min(remaining, NEXT_PAGE)} more{remaining > NEXT_PAGE && <span className="muted">{` · ${remaining} left`}</span>}
        </Button>
      ) : (q.data?.pages.length ?? 0) > 1 ? (
        <Button variant="secondary" size="sm" full dashed onClick={showFewer}>Show fewer</Button>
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
      transition={{ ...spring, delay: rowDelay(index) }}
      drag={draggable}
      dragSnapToOrigin
      dragElastic={0.9}
      dragTransition={{ bounceStiffness: 420, bounceDamping: 32 }}
      whileDrag={{ scale: 1.04, rotate: 1.5, zIndex: 30, boxShadow: 'var(--shadow-lift)', cursor: 'grabbing' }}
      whileHover={hoverLift}
      onDragStart={onDragStart}
      onDrag={(e) => { const p = e as PointerEvent; onDrag(p.clientX, p.clientY) }}
      onDragEnd={(e) => { const p = e as PointerEvent; onDrop(p.clientX, p.clientY) }}
      onClick={onOpen}
      tabIndex={0}
      onKeyDown={(e) => e.key === 'Enter' && onOpen()}
      aria-label={`${v.model}, ${v.unit}`}
      className="stack"
      style={{ position: 'relative', borderRadius: 'var(--r-tile)', background: 'var(--surface)', overflow: 'hidden', cursor: draggable ? 'grab' : 'pointer', touchAction: 'none' }}
    >
      <Img src={v.imageUrl} draggable={false} style={{ width: '100%', height: 96, objectFit: 'cover', pointerEvents: 'none' }} />
      <span style={{ position: 'absolute', top: 8, right: 8, width: 28, height: 28, borderRadius: 'var(--r-xs)', background: 'color-mix(in srgb, var(--surface) 85%, transparent)', display: 'grid', placeItems: 'center', color: 'var(--ink-2)' }} aria-hidden><GripVertical size={16} /></span>
      <div className="stack gap-4" style={{ padding: '12px 16px 16px' }}>
        <div className="row between gap-8">
          <span className="row gap-4 title" style={{ whiteSpace: 'nowrap', minWidth: 0 }}>{v.model}{v.electric && <Zap size={14} color="var(--gold)" />}</span>
          <span className="fine" style={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{v.className}</span>
        </div>
        <div className="tab fine">{v.unit} · {v.plate}</div>
        <div className="row gap-8 detail" style={{ marginTop: 4, color: v.status === 'maintenance' ? 'var(--danger)' : undefined }}><NoteIcon size={14} style={{ flexShrink: 0 }} />{v.note}</div>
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
      <Field label="VIN" icon={<Search size={18} />} value={vin} maxLength={17} onChange={(e) => setVin(e.target.value.toUpperCase().replace(/\s/g, ''))} error={vinError || errors.vin} hint={vin.length < 17 ? `${17 - vin.length} characters to go` : decoded ? undefined : 'Looking it up…'} />
      <AnimatePresence>
        {decoded && (
          <motion.div {...collapse}>
            <div className="row gap-12 inset" style={{ background: 'var(--accent-bg)' }}>
              <Img src={decoded.imageUrl} className="thumb" />
              <div>
                <div className="title">{decoded.year} {decoded.model}</div>
                <div className="detail" style={{ color: 'var(--accent)' }}>Suggested class {classLabel(decoded.suggestedClassId)} · {decoded.seats} seats · {decoded.bags} bags</div>
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
      <div className="row-fields">
        <SelectField label="Class" value={form.classId} onChange={(v) => setForm({ ...form, classId: v as ClassId })} options={CLASS_IDS.map((c) => [c, classLabel(c)])} />
        <Field label="Plate" value={form.plate} onChange={(e) => setForm({ ...form, plate: e.target.value })} error={errors.plate} placeholder="F-LT 662" />
      </div>
      <div className="row-fields">
        <Field label="Home spot" icon={<MapPin size={18} />} value={form.homeSpot} onChange={(e) => setForm({ ...form, homeSpot: e.target.value })} />
        <Field label="Odometer (km)" inputMode="numeric" value={form.odometer} onChange={(e) => setForm({ ...form, odometer: e.target.value })} />
      </div>
      <div className="stack gap-8">
        <span className="field-label" id="avail-label">When can customers book it?</span>
        <RadioGroup label="When can customers book it?" className="stack gap-8" value={form.availableImmediately} onChange={(v) => setForm({ ...form, availableImmediately: v })}>
          <ChoiceCard value={true} title="Right away" detail="Goes to Available as soon as you save." />
          <ChoiceCard value={false} title="After the intake inspection" detail="Opens a checklist for the lot team first." />
        </RadioGroup>
      </div>
      {create.error && !Object.keys(errors).length && <Notice tone="red">{(create.error as Error).message}</Notice>}
    </Sheet>
  )
}

