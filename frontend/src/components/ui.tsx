import { AnimatePresence, LayoutGroup, animate, motion, useMotionValue, useReducedMotion, useTransform } from 'motion/react'
import { Check, CircleAlert, LoaderCircle, Route, TriangleAlert, X } from 'lucide-react'
import { createPortal } from 'react-dom'
import { createContext, useContext, useEffect, useId, useRef, useState, type ComponentProps, type CSSProperties, type KeyboardEvent, type ReactNode } from 'react'
import type { CheckStatus, QuoteLine, TimelineStep, VehicleStatus } from '../api/types'
import { eur, eurShort, signed } from '../lib/format'
import { useMediaQuery } from '../lib/hooks'
import { collapse, pop, spring, springFast, springPop, springSheet, tap } from '../lib/motion'

// ---------- Button ----------
type BtnProps = Omit<ComponentProps<typeof motion.button>, 'children'> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger'
  size?: 'sm' | 'md' | 'lg'
  full?: boolean
  dashed?: boolean
  loading?: boolean
  icon?: ReactNode
  trail?: ReactNode
  children?: ReactNode
}

export function Button({ variant = 'primary', size = 'md', full, dashed, loading, icon, trail, children, className = '', disabled, ...rest }: BtnProps) {
  return (
    <motion.button
      type="button"
      whileTap={disabled || loading ? undefined : tap}
      transition={springFast}
      className={`btn btn-${variant} ${size !== 'md' ? `btn-${size}` : ''} ${full ? 'btn-full' : ''} ${dashed ? 'btn-dashed' : ''} ${className}`}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...rest}
    >
      <AnimatePresence mode="popLayout" initial={false}>
        {loading ? (
          <motion.span key="l" {...pop} transition={springFast} style={{ display: 'grid' }}>
            <LoaderCircle size={18} className="spin" />
          </motion.span>
        ) : (
          icon && (
            <motion.span key="i" {...pop} transition={springFast} style={{ display: 'grid' }}>
              {icon}
            </motion.span>
          )
        )}
      </AnimatePresence>
      {children}
      {trail}
    </motion.button>
  )
}

// ---------- Fields ----------
function FieldMessage({ id, error, hint }: { id: string; error?: string; hint?: string }) {
  return (
    <AnimatePresence initial={false} mode="wait">
      {error ? (
        <motion.span key="e" id={id} className="field-error" {...collapse} transition={springFast}>
          <TriangleAlert size={14} strokeWidth={2} />
          {error}
        </motion.span>
      ) : hint ? (
        <motion.span key="h" id={id} className="field-hint" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={springFast}>
          {hint}
        </motion.span>
      ) : null}
    </AnimatePresence>
  )
}

const shake = (on: boolean) => (on ? { x: [0, -6, 6, -3, 3, 0] } : { x: 0 })

type FieldProps = ComponentProps<'input'> & { label: string; icon?: ReactNode; hint?: string; error?: string }

export function Field({ label, icon, hint, error, style, ...input }: FieldProps) {
  const id = useId()
  return (
    <div className="field" data-invalid={!!error} style={style}>
      <label className="field-label" htmlFor={id}>{label}</label>
      <motion.div className="field-box" animate={shake(!!error)} transition={{ duration: 0.35 }}>
        {icon}
        <input id={id} aria-invalid={!!error} aria-describedby={error || hint ? `${id}-msg` : undefined} {...input} />
      </motion.div>
      <FieldMessage id={`${id}-msg`} error={error} hint={hint} />
    </div>
  )
}

type SelectProps = { label: string; icon?: ReactNode; value: string; onChange: (v: string) => void; options: [string, string][]; error?: string; hint?: string; style?: CSSProperties }

/** A labelled select with the same box, height and error treatment as Field. */
export function SelectField({ label, icon, value, onChange, options, error, hint, style }: SelectProps) {
  const id = useId()
  return (
    <div className="field" data-invalid={!!error} style={style}>
      <label className="field-label" htmlFor={id}>{label}</label>
      <motion.div className="field-box" animate={shake(!!error)} transition={{ duration: 0.35 }}>
        {icon}
        <select id={id} value={value} onChange={(e) => onChange(e.target.value)} aria-invalid={!!error} aria-describedby={error || hint ? `${id}-msg` : undefined}>
          {options.length === 0 && <option value={value}>{value}</option>}
          {options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </select>
      </motion.div>
      <FieldMessage id={`${id}-msg`} error={error} hint={hint} />
    </div>
  )
}

/** A compact pill select for toolbars and filters. The label is read out, not shown. */
export function PillSelect({ label, icon, value, onChange, options, size = 'sm', invalid }: { label: string; icon?: ReactNode; value: string; onChange: (v: string) => void; options: [string, string][]; size?: 'xs' | 'sm'; invalid?: boolean }) {
  return (
    <label className={`field-box ${size === 'xs' ? 'pill-xs' : 'pill'}`} data-invalid={invalid || undefined}>
      {icon}
      <span className="sr-only">{label}</span>
      <select value={value} onChange={(e) => onChange(e.target.value)} aria-invalid={invalid || undefined}>
        {options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
      </select>
    </label>
  )
}

export function SearchBox({ label, placeholder, value, onChange, icon, width = 280 }: { label: string; placeholder: string; value: string; onChange: (v: string) => void; icon: ReactNode; width?: number }) {
  return (
    <label className="field-box pill" style={{ width, maxWidth: '100%' }}>
      {icon}
      <input type="search" placeholder={placeholder} aria-label={label} value={value} onChange={(e) => onChange(e.target.value)} />
    </label>
  )
}

// ---------- Radio groups: arrow keys move the selection, Tab leaves the group ----------
type RadioCtx = { value: unknown; onChange: (v: never) => void }
const RadioContext = createContext<RadioCtx | null>(null)

function onArrowKeys(e: KeyboardEvent<HTMLElement>) {
  const dir = e.key === 'ArrowRight' || e.key === 'ArrowDown' ? 1 : e.key === 'ArrowLeft' || e.key === 'ArrowUp' ? -1 : 0
  if (!dir) return
  const items = [...e.currentTarget.querySelectorAll<HTMLElement>('[role="radio"]:not(:disabled), [role="tab"]:not(:disabled)')]
  const i = items.indexOf(document.activeElement as HTMLElement)
  if (i < 0) return
  e.preventDefault()
  const next = items[(i + dir + items.length) % items.length]
  next.focus()
  next.click()
}

type GroupProps<T> = Omit<ComponentProps<typeof motion.div>, 'onChange' | 'children'> & { value: T; onChange: (v: T) => void; label: string; children: ReactNode }

export function RadioGroup<T>({ value, onChange, label, children, ...rest }: GroupProps<T>) {
  return (
    <RadioContext.Provider value={{ value, onChange: onChange as (v: never) => void }}>
      <motion.div role="radiogroup" aria-label={label} onKeyDown={onArrowKeys} {...rest}>{children}</motion.div>
    </RadioContext.Provider>
  )
}

function useRadio<T>(value: T) {
  const ctx = useContext(RadioContext)!
  const checked = ctx.value === value
  return { checked, props: { role: 'radio' as const, 'aria-checked': checked, tabIndex: checked ? 0 : -1, onClick: () => (ctx.onChange as (v: T) => void)(value) } }
}

/** For a custom radio inside a RadioGroup: the click handler that selects `value`. */
export function useSetRadio<T>(value: T) {
  const ctx = useContext(RadioContext)!
  return () => (ctx.onChange as (v: T) => void)(value)
}

function Dot({ on }: { on: boolean }) {
  return (
    <span className="choice-dot" aria-hidden>
      <AnimatePresence initial={false}>{on && <motion.span initial={{ scale: 0 }} animate={{ scale: 1 }} exit={{ scale: 0 }} transition={springPop} />}</AnimatePresence>
    </span>
  )
}

type ChoiceProps<T> = Omit<ComponentProps<typeof motion.button>, 'value' | 'title' | 'children'> & { value: T; title?: ReactNode; detail?: ReactNode; foot?: ReactNode; media?: ReactNode; children?: ReactNode }

/** The one selectable card. Put it inside a RadioGroup; cards in a grid row stretch to the same height. */
export function ChoiceCard<T>({ value, title, detail, foot, media, children, className = '', ...rest }: ChoiceProps<T>) {
  const { checked, props } = useRadio(value)
  return (
    <motion.button type="button" whileTap={tap} transition={springFast} className={`choice ${media ? 'choice-media' : ''} ${className}`} {...props} {...rest}>
      {media ? (
        <>
          {media}
          <Dot on={checked} />
          {children}
        </>
      ) : (
        <>
          <span className="choice-head"><span className="title">{title}</span><Dot on={checked} /></span>
          {detail && <span className="detail">{detail}</span>}
          {children}
          {foot && <span className="choice-foot">{foot}</span>}
        </>
      )}
    </motion.button>
  )
}

type SegOption<T> = { value: T; label: ReactNode; count?: number; ariaLabel?: string }

/** Pills with a thumb that slides to the selected one. `tabs` switches the roles for a tab strip. */
export function Segmented<T extends string | number>({ value, onChange, options, label, tabs, track, fill, wrap }: { value: T; onChange: (v: T) => void; options: SegOption<T>[]; label: string; tabs?: boolean; track?: boolean; fill?: boolean; wrap?: boolean }) {
  const id = useId()
  return (
    <LayoutGroup id={id}>
      <div role={tabs ? 'tablist' : 'radiogroup'} aria-label={label} onKeyDown={onArrowKeys} className={`seg ${track ? 'seg-track' : ''} ${fill ? 'seg-fill' : ''} ${wrap ? 'wrap' : ''}`}>
        {options.map((o) => {
          const on = o.value === value
          return (
            <motion.button key={o.value} type="button" role={tabs ? 'tab' : 'radio'} {...(tabs ? { 'aria-selected': on } : { 'aria-checked': on })} aria-label={o.ariaLabel} tabIndex={on ? 0 : -1} data-on={on}
              className="seg-item" whileTap={tap} transition={springFast} onClick={() => onChange(o.value)}>
              {on && <motion.span layoutId="thumb" className="seg-thumb" transition={spring} />}
              {o.label}
              {o.count !== undefined && <span className="seg-count">{o.count}</span>}
            </motion.button>
          )
        })}
      </div>
    </LayoutGroup>
  )
}

/** A pill that toggles on and off; the leading icon turns into a tick. */
export function Chip({ on, onChange, icon, children, sub }: { on: boolean; onChange: () => void; icon: ReactNode; children: ReactNode; sub?: ReactNode }) {
  return (
    <motion.button type="button" className="chip" aria-pressed={on} onClick={onChange} whileTap={tap} transition={springFast}>
      <AnimatePresence mode="popLayout" initial={false}>
        <motion.span key={on ? 'on' : 'off'} {...pop} transition={springFast} style={{ display: 'grid' }}>
          {on ? <Check size={16} strokeWidth={2.5} /> : icon}
        </motion.span>
      </AnimatePresence>
      {children}
      {sub && <span className="chip-sub">{sub}</span>}
    </motion.button>
  )
}

export function Switch({ on, onChange, label }: { on: boolean; onChange: () => void; label: string }) {
  return (
    <button type="button" className="switch" role="switch" aria-checked={on} aria-label={label} onClick={onChange}>
      <motion.span layout transition={springPop} />
    </button>
  )
}

export function IconTile({ on, children }: { on?: boolean; children: ReactNode }) {
  return <span className="icon-tile" data-on={on || undefined} aria-hidden>{children}</span>
}

/** An image that fades in over a sand placeholder once it has loaded. */
export function Img({ className = '', alt = '', ...img }: ComponentProps<'img'>) {
  const [loaded, setLoaded] = useState(false)
  return <img loading="lazy" decoding="async" alt={alt} {...img} ref={(el) => { if (el?.complete) setLoaded(true) }} onLoad={() => setLoaded(true)} data-loaded={loaded} className={`img ${className}`} />
}

// ---------- Brand ----------
export function Brand({ to = '/' }: { to?: string }) {
  return (
    <a className="brand" href={to}>
      <Route size={22} strokeWidth={2} />
      <span className="brand-word">roam</span>
    </a>
  )
}

// ---------- Tag ----------
type Tone = 'green' | 'gold' | 'red' | 'blue' | 'neutral' | 'quiet'

export function Tag({ tone = 'quiet', children, icon }: { tone?: Tone; children: ReactNode; icon?: ReactNode }) {
  return <span className={`tag tag-${tone}`}>{icon}{children}</span>
}

/** A tag whose value can change: the old one pops out, the new one pops in. */
export function LiveTag({ id, tone, children, icon }: { id: string; tone?: Tone; children: ReactNode; icon?: ReactNode }) {
  return (
    <AnimatePresence mode="popLayout" initial={false}>
      <motion.span key={id} {...pop} style={{ display: 'inline-flex' }}>
        <Tag tone={tone} icon={icon}>{children}</Tag>
      </motion.span>
    </AnimatePresence>
  )
}

export const STATUS_META: Record<VehicleStatus, { label: string; tone: 'green' | 'blue' | 'neutral' | 'red' | 'quiet' }> = {
  available: { label: 'Available', tone: 'green' },
  reserved: { label: 'Reserved', tone: 'blue' },
  on_rent: { label: 'On rent', tone: 'neutral' },
  maintenance: { label: 'Maintenance', tone: 'red' },
  retired: { label: 'Retired', tone: 'quiet' },
}

// ---------- Money ----------
export function AnimatedMoney({ value, className, stale }: { value: number; className?: string; stale?: boolean }) {
  const reduce = useReducedMotion()
  const mv = useMotionValue(value)
  const text = useTransform(mv, (v) => eur(v))
  useEffect(() => {
    if (reduce) {
      mv.set(value)
      return
    }
    const c = animate(mv, value, { type: 'spring', bounce: 0, duration: 0.45 })
    return () => c.stop()
  }, [value, mv, reduce])
  // Screen readers get the settled amount once, not every frame of the count.
  return (
    <span className={`tab ${className ?? ''}`} data-stale={stale || undefined}>
      <motion.span aria-hidden>{text}</motion.span>
      <span className="sr-only" aria-live="polite">{eur(value)}</span>
    </span>
  )
}

export function PerDay({ amount, large }: { amount: number; large?: boolean }) {
  return <span className={`per-day ${large ? 'per-day-lg' : ''}`}>{large ? eur(amount) : eurShort(amount)}<span> /day</span></span>
}

export function TotalRow({ label, value, stale }: { label: string; value: number | undefined; stale?: boolean }) {
  return (
    <div className="total-row">
      <span className="total-label">{label}</span>
      {value === undefined ? <span className="total-amt muted">—</span> : <AnimatedMoney value={value} className="total-amt" stale={stale} />}
    </div>
  )
}

/** One animated money line. Rows open and close as lines come and go. */
export function MoneyRow({ label, detail, amount, tone }: { label: ReactNode; detail?: ReactNode; amount: ReactNode; tone?: 'saving' | 'skip' | 'charge' }) {
  return (
    <motion.div layout="position" {...collapse}>
      <div className="money-row">
        <div>
          {label}
          {detail && <div className="sub">{detail}</div>}
        </div>
        <span className={`amt ${tone ? `amt-${tone}` : ''}`}>{amount}</span>
      </div>
    </motion.div>
  )
}

export function PriceLines({ lines }: { lines: QuoteLine[] | undefined }) {
  if (!lines) return <SkeletonRows n={5} />
  return (
    <AnimatePresence initial={false}>
      {lines.map((l) => (
        <MoneyRow key={`${l.pluginId}:${l.label}`} label={l.label} detail={l.detail} amount={l.kind === 'base' ? eur(l.amount) : signed(l.amount)} tone={l.kind === 'skipped' ? 'skip' : l.amount < 0 ? 'saving' : undefined} />
      ))}
    </AnimatePresence>
  )
}

// ---------- Sticky call to action ----------
/**
 * The step's main action. On a phone it is pinned to the bottom of the screen (with the total, when given)
 * so it is always one tap away; on wider screens it renders in place.
 * It is portalled to <body> so page transitions, which transform their container, can't move it.
 */
export function StickyCta({ total, children }: { total?: number; children: ReactNode }) {
  const phone = useMediaQuery('(max-width: 720px)')
  const bar = useRef<HTMLDivElement>(null)
  // The page reserves the bar's height, so the last of the content can scroll clear of it.
  useEffect(() => {
    const el = bar.current
    if (!phone || !el) return
    const root = document.documentElement
    const sync = () => root.style.setProperty('--cta-h', `${el.offsetHeight}px`)
    const ro = new ResizeObserver(sync)
    ro.observe(el)
    sync()
    return () => {
      ro.disconnect()
      root.style.removeProperty('--cta-h')
    }
  }, [phone])
  if (!phone) return <>{children}</>
  return createPortal(
    <motion.div ref={bar} className="cta-bar" initial={{ y: '100%' }} animate={{ y: 0 }} transition={{ ...spring, delay: 0.1 }}>
      {total !== undefined && (
        <div className="row between baseline">
          <span className="title">Total</span>
          <AnimatedMoney value={total} className="figure" />
        </div>
      )}
      {children}
    </motion.div>,
    document.body,
  )
}

// ---------- Skeleton ----------
export function Skeleton({ w = '100%', h = 14, r }: { w?: number | string; h?: number; r?: number | string }) {
  return <div className="skeleton" style={{ width: w, height: h, borderRadius: r }} aria-hidden />
}

export function SkeletonRows({ n = 4 }: { n?: number }) {
  return (
    <div className="stack gap-16" style={{ padding: '12px 0' }} aria-label="Loading" role="status">
      {Array.from({ length: n }, (_, i) => (
        <div key={i} className="row between">
          <Skeleton w={`${50 + ((i * 17) % 35)}%`} />
          <Skeleton w={64} />
        </div>
      ))}
    </div>
  )
}

// ---------- Notice ----------
export function Notice({ tone, children, icon }: { tone: 'red' | 'green' | 'gold'; children: ReactNode; icon?: ReactNode }) {
  return (
    <motion.div className={`notice notice-${tone}`} role={tone === 'red' ? 'alert' : 'status'} initial={{ opacity: 0, y: -6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={spring}>
      {icon ?? <CircleAlert size={18} strokeWidth={2} />}
      <span>{children}</span>
    </motion.div>
  )
}

// ---------- Sheet (slides in from the right, leaves the same way) ----------
const FOCUSABLE = 'a[href], button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), [tabindex]:not([tabindex="-1"])'

export function Sheet({ open, onClose, title, children, footer }: { open: boolean; onClose: () => void; title: string; children: ReactNode; footer?: ReactNode }) {
  const panel = useRef<HTMLElement>(null)
  const close = useRef(onClose)
  useEffect(() => { close.current = onClose })
  // Keep focus inside the sheet while it is open, and hand it back to whatever opened it.
  useEffect(() => {
    if (!open) return
    const opener = document.activeElement as HTMLElement | null
    const frame = requestAnimationFrame(() => {
      if (panel.current && !panel.current.contains(document.activeElement)) panel.current.focus()
    })
    const onKey = (e: globalThis.KeyboardEvent) => {
      if (e.key === 'Escape') return close.current()
      if (e.key !== 'Tab' || !panel.current) return
      const items = [...panel.current.querySelectorAll<HTMLElement>(FOCUSABLE)]
      if (!items.length) return
      const first = items[0]
      const last = items[items.length - 1]
      const active = document.activeElement
      if (e.shiftKey && (active === first || active === panel.current)) { e.preventDefault(); last.focus() }
      else if (!e.shiftKey && active === last) { e.preventDefault(); first.focus() }
    }
    window.addEventListener('keydown', onKey)
    return () => {
      cancelAnimationFrame(frame)
      window.removeEventListener('keydown', onKey)
      opener?.focus?.()
    }
  }, [open])
  return (
    <AnimatePresence>
      {open && (
        <>
          <motion.div className="scrim" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={springFast} onClick={onClose} />
          <motion.aside
            ref={panel}
            tabIndex={-1}
            role="dialog"
            aria-modal="true"
            aria-label={title}
            className="sheet"
            initial={{ x: '100%' }}
            animate={{ x: 0 }}
            exit={{ x: '100%' }}
            transition={springSheet}
            drag="x"
            dragConstraints={{ left: 0, right: 0 }}
            dragElastic={{ left: 0.04, right: 0.6 }}
            onDragEnd={(_, info) => {
              if (info.offset.x > 140 || info.velocity.x > 600) onClose()
            }}
            style={{ outline: 0 }}
          >
            <div className="sheet-head">
              <h2 className="h1">{title}</h2>
              <button type="button" className="icon-btn" aria-label="Close" onClick={onClose}><X size={18} strokeWidth={2} /></button>
            </div>
            <div className="sheet-body">{children}</div>
            {footer && <div className="sheet-foot">{footer}</div>}
          </motion.aside>
        </>
      )}
    </AnimatePresence>
  )
}

// ---------- Check row (eligibility) ----------
const CHECK_TONE: Record<CheckStatus | 'pending', { bg: string; fg: string; icon: ReactNode }> = {
  pass: { bg: 'var(--accent-bg)', fg: 'var(--accent)', icon: <Check size={18} strokeWidth={2.5} /> },
  warn: { bg: 'var(--gold-bg)', fg: 'var(--gold)', icon: <TriangleAlert size={18} strokeWidth={2} /> },
  fail: { bg: 'var(--danger-bg)', fg: 'var(--danger)', icon: <X size={18} strokeWidth={2.5} /> },
  pending: { bg: 'var(--sand)', fg: 'var(--ink-3)', icon: <LoaderCircle size={18} className="spin" /> },
}

export function CheckRow({ title, detail, status, delay = 0 }: { title: string; detail: string; status: CheckStatus | 'pending' | 'idle'; delay?: number }) {
  if (status === 'idle')
    return (
      <li className="row gap-12">
        <span className="icon-tile" style={{ background: 'transparent', border: '2px dashed var(--line)' }} />
        <div>
          <div className="title">{title}</div>
          <div className="detail muted">{detail}</div>
        </div>
      </li>
    )
  const t = CHECK_TONE[status]
  return (
    <motion.li className="row gap-12 top" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay }}>
      <motion.span key={status} className="icon-tile" initial={{ scale: 0.4, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ ...(status === 'pending' ? springFast : springPop), delay }} style={{ background: t.bg, color: t.fg }}>
        {t.icon}
      </motion.span>
      <div>
        <div className="title">{title}</div>
        <div className="detail" style={status === 'fail' ? { color: 'var(--danger)', fontWeight: 600 } : status === 'warn' ? { color: 'var(--gold)', fontWeight: 600 } : undefined}>{detail}</div>
      </div>
    </motion.li>
  )
}

// ---------- Lifecycle timeline ----------
type StepState = TimelineStep['state']

/** A numbered-less step marker: filled when done, ringed when current. `tone` recolours the current ring (repairs use red). */
export function StepDot({ state, delay = 0, pulse, tone = 'accent' }: { state: StepState; delay?: number; pulse?: boolean; tone?: 'accent' | 'danger' }) {
  const ring = `var(--${tone})`
  const look =
    state === 'done'
      ? { background: 'var(--accent)', border: '2px solid var(--accent)' }
      : state === 'current'
        ? { background: 'var(--surface)', border: `2px solid ${ring}` }
        : { background: 'var(--surface)', border: '2px solid var(--line)' }
  return (
    <motion.span initial={{ scale: 0.5, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ ...springPop, delay }}
      style={{ display: 'grid', placeItems: 'center', width: 28, height: 28, borderRadius: '50%', flexShrink: 0, color: 'var(--on-accent)', ...look }}>
      {state === 'done' && <Check size={14} strokeWidth={2.5} />}
      {state === 'current' && (
        <motion.span style={{ width: 8, height: 8, borderRadius: '50%', background: ring }} animate={pulse ? { scale: [1, 1.35, 1] } : undefined} transition={{ duration: 1.8, repeat: Infinity, ease: 'easeInOut' }} />
      )}
    </motion.span>
  )
}

export function StepLine({ filled, vertical, delay = 0 }: { filled: boolean; vertical?: boolean; delay?: number }) {
  return (
    <span style={{ position: 'relative', flexGrow: 1, borderRadius: 1, background: 'var(--line)', overflow: 'hidden', ...(vertical ? { width: 2, minHeight: 24 } : { height: 2, margin: '0 8px' }) }}>
      <motion.span
        style={{ position: 'absolute', inset: 0, background: 'var(--accent)', transformOrigin: vertical ? 'top' : 'left' }}
        initial={vertical ? { scaleY: 0 } : { scaleX: 0 }}
        animate={vertical ? { scaleY: filled ? 1 : 0 } : { scaleX: filled ? 1 : 0 }}
        transition={{ ...spring, delay }}
      />
    </span>
  )
}

export function Timeline({ steps }: { steps: TimelineStep[] }) {
  const current = steps.findIndex((s) => s.state !== 'done')
  return (
    <ol className="row top" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
      {steps.map((s, i) => (
        <li key={s.id} className="stack gap-12" style={{ flex: '1 1 0', minWidth: 0 }}>
          <div className="row">
            <StepDot state={s.state} delay={i * 0.08} pulse={i === current} />
            {i < steps.length - 1 && <StepLine filled={s.state === 'done'} delay={0.1 + i * 0.08} />}
          </div>
          <div style={{ paddingRight: 12 }}>
            <div className="title" style={{ color: s.state === 'todo' ? 'var(--ink-3)' : undefined }}>{s.label}</div>
            <div className="detail muted">{s.detail}</div>
          </div>
        </li>
      ))}
    </ol>
  )
}

export function Empty({ icon, title, body, action }: { icon: ReactNode; title: string; body: string; action?: ReactNode }) {
  return (
    <motion.div className="stack gap-12" style={{ alignItems: 'center', textAlign: 'center', padding: '40px 16px' }} initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={spring}>
      <span className="icon-tile" style={{ width: 64, height: 64, borderRadius: 'var(--r-card)' }}>{icon}</span>
      <h2 className="h2">{title}</h2>
      <p className="body" style={{ maxWidth: 420 }}>{body}</p>
      {action}
    </motion.div>
  )
}
