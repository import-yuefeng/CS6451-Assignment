import { AnimatePresence, animate, motion, useMotionValue, useReducedMotion, useTransform } from 'motion/react'
import { Check, CircleAlert, LoaderCircle, Route, TriangleAlert, X } from 'lucide-react'
import { useEffect, useId, type ComponentProps, type ReactNode } from 'react'
import type { CheckStatus, QuoteLine, TimelineStep, VehicleStatus } from '../api/types'
import { eur, signed } from '../lib/format'
import { spring, springFast, springSheet } from '../lib/motion'

// ---------- Button ----------
type BtnProps = Omit<ComponentProps<typeof motion.button>, 'children'> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger'
  size?: 'sm' | 'md' | 'lg'
  full?: boolean
  loading?: boolean
  icon?: ReactNode
  trail?: ReactNode
  children?: ReactNode
}

export function Button({ variant = 'primary', size = 'md', full, loading, icon, trail, children, className = '', disabled, ...rest }: BtnProps) {
  return (
    <motion.button
      type="button"
      whileTap={disabled || loading ? undefined : { scale: 0.97 }}
      transition={springFast}
      className={`btn btn-${variant} ${size !== 'md' ? `btn-${size}` : ''} ${full ? 'btn-full' : ''} ${className}`}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...rest}
    >
      <AnimatePresence mode="popLayout" initial={false}>
        {loading ? (
          <motion.span key="l" initial={{ opacity: 0, scale: 0.6 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.6 }} transition={springFast} style={{ display: 'grid' }}>
            <LoaderCircle size={18} className="spin" />
          </motion.span>
        ) : (
          icon && (
            <motion.span key="i" initial={{ opacity: 0, scale: 0.6 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.6 }} transition={springFast} style={{ display: 'grid' }}>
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

// ---------- Field ----------
type FieldProps = ComponentProps<'input'> & { label: string; icon?: ReactNode; hint?: string; error?: string }

export function Field({ label, icon, hint, error, style, ...input }: FieldProps) {
  const id = useId()
  return (
    <div className="field" data-invalid={!!error} style={style}>
      <label className="field-label" htmlFor={id}>{label}</label>
      <motion.div className="field-box" animate={error ? { x: [0, -6, 6, -3, 3, 0] } : { x: 0 }} transition={{ duration: 0.35 }}>
        {icon}
        <input id={id} aria-invalid={!!error} aria-describedby={`${id}-msg`} {...input} />
      </motion.div>
      <AnimatePresence initial={false} mode="wait">
        {error ? (
          <motion.span key="e" id={`${id}-msg`} className="field-error" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} transition={springFast}>
            <TriangleAlert size={14} strokeWidth={2.25} />
            {error}
          </motion.span>
        ) : hint ? (
          <motion.span key="h" id={`${id}-msg`} className="field-hint" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
            {hint}
          </motion.span>
        ) : null}
      </AnimatePresence>
    </div>
  )
}

// ---------- Brand ----------
export function Brand({ to = '/' }: { to?: string }) {
  return (
    <a className="brand" href={to}>
      <Route size={22} strokeWidth={2.25} />
      roam
    </a>
  )
}

// ---------- Tag ----------
export function Tag({ tone = 'quiet', children, icon }: { tone?: 'green' | 'gold' | 'red' | 'blue' | 'neutral' | 'quiet'; children: ReactNode; icon?: ReactNode }) {
  return <span className={`tag tag-${tone}`}>{icon}{children}</span>
}

export const STATUS_META: Record<VehicleStatus, { label: string; tone: 'green' | 'blue' | 'neutral' | 'red' | 'quiet' }> = {
  available: { label: 'Available', tone: 'green' },
  reserved: { label: 'Reserved', tone: 'blue' },
  on_rent: { label: 'On rent', tone: 'neutral' },
  maintenance: { label: 'Maintenance', tone: 'red' },
  retired: { label: 'Retired', tone: 'quiet' },
}

// ---------- Money ----------
export function AnimatedMoney({ value, className, style }: { value: number; className?: string; style?: React.CSSProperties }) {
  const reduce = useReducedMotion()
  const mv = useMotionValue(value)
  const text = useTransform(mv, (v) => eur(v))
  useEffect(() => {
    if (reduce) {
      mv.set(value)
      return
    }
    const c = animate(mv, value, { type: 'spring', bounce: 0, duration: 0.6 })
    return () => c.stop()
  }, [value, mv, reduce])
  return <motion.span className={`tab ${className ?? ''}`} style={style} aria-live="polite">{text}</motion.span>
}

export function PriceLines({ lines, loading }: { lines: QuoteLine[] | undefined; loading?: boolean }) {
  if (!lines) return <SkeletonRows n={6} />
  return (
    <motion.div animate={{ opacity: loading ? 0.55 : 1 }} transition={springFast}>
      <AnimatePresence initial={false}>
        {lines.map((l) => (
          <motion.div
            key={`${l.pluginId}:${l.label}`}
            layout="position"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
            transition={spring}
            style={{ overflow: 'hidden' }}
          >
            <div className="money-row">
              <div>
                {l.label}
                {l.detail && <div className="sub">{l.detail}</div>}
              </div>
              <span className={`amt ${l.kind === 'skipped' ? 'amt-skip' : l.amount < 0 ? 'amt-saving' : ''}`}>
                {l.kind === 'base' ? eur(l.amount) : signed(l.amount)}
              </span>
            </div>
          </motion.div>
        ))}
      </AnimatePresence>
    </motion.div>
  )
}

// ---------- Skeleton ----------
export function Skeleton({ w = '100%', h = 14, r }: { w?: number | string; h?: number; r?: number }) {
  return <div className="skeleton" style={{ width: w, height: h, borderRadius: r }} aria-hidden />
}

export function SkeletonRows({ n = 4 }: { n?: number }) {
  return (
    <div className="stack gap-14" style={{ padding: '10px 0' }} aria-label="Loading" role="status">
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
    <motion.div className={`notice notice-${tone}`} role={tone === 'red' ? 'alert' : 'status'} initial={{ opacity: 0, y: -6 }} animate={{ opacity: 1, y: 0 }} transition={spring}>
      {icon ?? <CircleAlert size={18} strokeWidth={2} />}
      <span>{children}</span>
    </motion.div>
  )
}

// ---------- Sheet (slides in from the right, leaves the same way) ----------
export function Sheet({ open, onClose, title, children, footer }: { open: boolean; onClose: () => void; title: string; children: ReactNode; footer?: ReactNode }) {
  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open, onClose])
  return (
    <AnimatePresence>
      {open && (
        <>
          <motion.div className="scrim" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.25 }} onClick={onClose} />
          <motion.aside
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
          >
            <div className="sheet-head">
              <h2 className="h1" style={{ fontSize: 32 }}>{title}</h2>
              <button className="icon-btn" aria-label="Close" onClick={onClose}><X size={18} strokeWidth={2} /></button>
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
  warn: { bg: 'var(--gold-bg)', fg: 'var(--gold)', icon: <TriangleAlert size={17} strokeWidth={2.25} /> },
  fail: { bg: 'var(--danger-bg)', fg: 'var(--danger)', icon: <X size={18} strokeWidth={2.5} /> },
  pending: { bg: 'var(--sand)', fg: 'var(--ink-3)', icon: <LoaderCircle size={17} className="spin" /> },
}

export function CheckRow({ title, detail, status, delay = 0 }: { title: string; detail: string; status: CheckStatus | 'pending'; delay?: number }) {
  const t = CHECK_TONE[status]
  return (
    <motion.li className="row gap-14 divider" style={{ padding: '14px 0', alignItems: 'flex-start' }} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay }}>
      <motion.span
        key={status}
        initial={{ scale: 0.4, opacity: 0 }}
        animate={{ scale: 1, opacity: 1, backgroundColor: t.bg, color: t.fg }}
        transition={{ type: 'spring', bounce: status === 'pending' ? 0 : 0.45, duration: 0.45, delay }}
        style={{ display: 'grid', placeItems: 'center', width: 36, height: 36, borderRadius: '50%', flexShrink: 0 }}
      >
        {t.icon}
      </motion.span>
      <div>
        <div style={{ fontSize: 15, fontWeight: 700 }}>{title}</div>
        <div style={{ fontSize: 13, marginTop: 2, color: status === 'fail' ? 'var(--danger)' : status === 'warn' ? 'var(--gold)' : 'var(--ink-2)', fontWeight: status === 'fail' || status === 'warn' ? 600 : 400 }}>{detail}</div>
      </div>
    </motion.li>
  )
}

// ---------- Lifecycle timeline ----------
export function Timeline({ steps, vertical }: { steps: TimelineStep[]; vertical?: boolean }) {
  const doneIdx = steps.findIndex((s) => s.state !== 'done')
  return (
    <ol className={vertical ? 'stack' : 'row'} style={{ listStyle: 'none', margin: 0, padding: 0, alignItems: 'stretch' }}>
      {steps.map((s, i) => {
        const dot =
          s.state === 'done'
            ? { background: 'var(--accent)', color: 'var(--on-accent)', border: '0px solid transparent' }
            : s.state === 'current'
              ? { background: 'var(--surface)', color: 'var(--accent)', border: '3px solid var(--accent)' }
              : { background: 'var(--surface)', color: 'var(--ink-3)', border: '2px solid var(--line)' }
        const filled = s.state === 'done'
        const connector = i < steps.length - 1 && (
          <span style={{ position: 'relative', flexGrow: 1, [vertical ? 'width' : 'height']: vertical ? 2 : 3, [vertical ? 'minHeight' : 'margin']: vertical ? 22 : '0 8px', background: 'var(--line)', borderRadius: 2, overflow: 'hidden' }}>
            <motion.span
              style={{ position: 'absolute', inset: 0, background: 'var(--accent)', transformOrigin: vertical ? 'top' : 'left' }}
              initial={{ [vertical ? 'scaleY' : 'scaleX']: 0 }}
              animate={{ [vertical ? 'scaleY' : 'scaleX']: filled ? 1 : 0 }}
              transition={{ ...spring, duration: 0.6, delay: 0.15 + i * 0.12 }}
            />
          </span>
        )
        const dotEl = (
          <motion.span
            initial={{ scale: 0.5, opacity: 0 }}
            animate={{ scale: 1, opacity: 1, ...dot }}
            transition={{ type: 'spring', bounce: 0.35, duration: 0.45, delay: i * 0.12 }}
            style={{ display: 'grid', placeItems: 'center', width: vertical ? 28 : 32, height: vertical ? 28 : 32, borderRadius: '50%', flexShrink: 0, boxSizing: 'border-box' }}
          >
            {s.state === 'done' && <Check size={vertical ? 14 : 16} strokeWidth={2.5} />}
            {s.state === 'current' && i === doneIdx && (
              <motion.span
                style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--accent)' }}
                animate={{ scale: [1, 1.35, 1] }}
                transition={{ duration: 1.8, repeat: Infinity, ease: 'easeInOut' }}
              />
            )}
          </motion.span>
        )
        const text = (
          <div style={{ paddingTop: vertical ? 3 : 0 }}>
            <div style={{ fontSize: 15, fontWeight: 700, color: s.state === 'todo' ? 'var(--ink-3)' : 'var(--ink)' }}>{s.label}</div>
            <div style={{ fontSize: 13, color: 'var(--ink-3)' }}>{s.detail}</div>
          </div>
        )
        return vertical ? (
          <li key={s.id} style={{ display: 'grid', gridTemplateColumns: '28px minmax(0,1fr)', gap: 12, minHeight: 52 }}>
            <div className="stack" style={{ alignItems: 'center' }}>{dotEl}{connector}</div>
            {text}
          </li>
        ) : (
          <li key={s.id} className="stack gap-10" style={{ flex: '1 1 0' }}>
            <div className="row">{dotEl}{connector}</div>
            {text}
          </li>
        )
      })}
    </ol>
  )
}

export function Empty({ icon, title, body, action }: { icon: ReactNode; title: string; body: string; action?: ReactNode }) {
  return (
    <motion.div className="stack gap-12" style={{ alignItems: 'center', textAlign: 'center', padding: '40px 16px' }} initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={spring}>
      <span style={{ display: 'grid', placeItems: 'center', width: 64, height: 64, borderRadius: 20, background: 'var(--sand)', color: 'var(--ink-2)' }}>{icon}</span>
      <h2 className="h2">{title}</h2>
      <p className="ink2" style={{ margin: 0, maxWidth: 420, lineHeight: 1.5 }}>{body}</p>
      {action}
    </motion.div>
  )
}
