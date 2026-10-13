import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { Check, ChevronDown, LogOut, MapPin, Search, Star } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Link, Navigate, NavLink, useLocation, useNavigate, useOutlet } from 'react-router'
import { SignInSheet } from './components/SignIn'
import { Brand, Button, Skeleton } from './components/ui'
import { fmtDay } from './lib/format'
import { spring, springFast, stepVariants } from './lib/motion'
import { BranchProvider, useBranch } from './state/branch'
import { useDraft } from './state/draft'
import { tierName, useMe, useSignInPrompt, useSignOut, useStaffMe } from './state/session'

const STEPS = [
  { label: 'Trip', path: '/' },
  { label: 'Car', path: '/cars' },
  { label: 'Extras', path: '/book/extras' },
  { label: 'Driver', path: '/book/driver' },
  { label: 'Review', path: '/book/review' },
]

function stepIndex(path: string) {
  const i = STEPS.findIndex((s) => s.path === path)
  return i === -1 ? (path.startsWith('/bookings') ? STEPS.length : -1) : i
}

function Stepper({ active }: { active: number }) {
  return (
    <LayoutGroup id="stepper">
      <ol className="row gap-6" style={{ listStyle: 'none', margin: 0, padding: 0 }} aria-label="Booking steps">
        {STEPS.map((s, i) => {
          const done = i < active
          const cur = i === active
          return (
            <li key={s.label}>
              <Link
                to={done ? s.path : '#'}
                aria-current={cur ? 'step' : undefined}
                onClick={(e) => !done && e.preventDefault()}
                className="row gap-6"
                style={{ position: 'relative', isolation: 'isolate', height: 32, padding: '0 12px', borderRadius: 999, fontSize: 13, fontWeight: 600, textDecoration: 'none', color: cur ? 'var(--on-accent)' : done ? 'var(--accent)' : 'var(--ink-3)', cursor: done ? 'pointer' : 'default', transition: 'color 200ms ease' }}
              >
                {cur && <motion.span layoutId="step-pill" className="nav-pill" transition={spring} />}
                <AnimatePresence initial={false}>
                  {done && (
                    <motion.span initial={{ width: 0, opacity: 0 }} animate={{ width: 13, opacity: 1 }} exit={{ width: 0, opacity: 0 }} transition={springFast} style={{ display: 'grid', overflow: 'hidden' }}>
                      <Check size={13} strokeWidth={2.5} />
                    </motion.span>
                  )}
                </AnimatePresence>
                {s.label}
              </Link>
            </li>
          )
        })}
      </ol>
    </LayoutGroup>
  )
}

function TripPill() {
  const [draft] = useDraft()
  const nav = useNavigate()
  const t = draft.trip
  return (
    <div className="row gap-4 card-sm" style={{ height: 48, padding: '0 6px 0 18px', borderRadius: 999, fontSize: 14, boxShadow: 'none', border: '1px solid var(--line)' }}>
      <span style={{ fontWeight: 600 }}>{t.pickup} → {t.dropoff}</span>
      <span className="muted" style={{ padding: '0 10px' }}>·</span>
      <span className="tab">{fmtDay(t.from)} – {fmtDay(t.to)}</span>
      <span className="muted" style={{ padding: '0 10px' }}>·</span>
      <span>Age {t.driverAge}{t.driverAge >= 30 ? '+' : ''}</span>
      <motion.button whileTap={{ scale: 0.92 }} transition={springFast} aria-label="Edit trip" onClick={() => nav('/')} className="icon-btn" style={{ marginLeft: 10, width: 36, height: 36, background: 'var(--accent)', color: 'var(--on-accent)', boxShadow: 'none' }}>
        <Search size={16} strokeWidth={2} />
      </motion.button>
    </div>
  )
}

/** A small menu anchored to its trigger: it grows out of the button and closes the same way. */
function Menu({ trigger, label, children }: { trigger: ReactNode; label: string; children: (close: () => void) => ReactNode }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const onDown = (e: PointerEvent) => !ref.current?.contains(e.target as Node) && setOpen(false)
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    window.addEventListener('pointerdown', onDown)
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('pointerdown', onDown)
      window.removeEventListener('keydown', onKey)
    }
  }, [open])
  return (
    <div ref={ref} style={{ position: 'relative' }}>
      <button aria-haspopup="menu" aria-expanded={open} aria-label={label} onClick={() => setOpen((o) => !o)} className="row gap-8" style={{ border: 0, background: 'transparent', cursor: 'pointer', fontSize: 14, fontWeight: 600, padding: 4, borderRadius: 999 }}>
        {trigger}
        <ChevronDown size={15} />
      </button>
      <AnimatePresence>
        {open && (
          <motion.div role="menu" initial={{ opacity: 0, scale: 0.92, y: -4 }} animate={{ opacity: 1, scale: 1, y: 0 }} exit={{ opacity: 0, scale: 0.92, y: -4 }} transition={springFast}
            className="card stack gap-4" style={{ position: 'absolute', right: 0, top: 'calc(100% + 8px)', minWidth: 240, padding: 8, transformOrigin: 'top right', zIndex: 30 }}>
            {children(() => setOpen(false))}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}

const menuItem = { display: 'flex', alignItems: 'center', gap: 10, width: '100%', height: 40, padding: '0 12px', border: 0, borderRadius: 10, background: 'transparent', cursor: 'pointer', fontSize: 14, fontWeight: 600, textAlign: 'left' as const }

function Member() {
  const { data: me, isLoading } = useMe()
  const prompt = useSignInPrompt()
  const signOut = useSignOut()
  const nav = useNavigate()
  if (isLoading) return <Skeleton w={110} h={26} r={999} />
  if (!me) return <Button variant="secondary" size="sm" onClick={() => prompt.request()}>Sign in</Button>
  return (
    <Menu label="Account" trigger={<><span className={`tag ${me.tier === 'gold' ? 'tag-gold' : me.tier === 'silver' ? 'tag-quiet' : 'tag-blue'}`}><Star size={12} strokeWidth={2} />{tierName(me.tier)}</span>{me.firstName}</>}>
      {(close) => (
        <>
          <div style={{ padding: '8px 12px 10px' }}>
            <div style={{ fontWeight: 700 }}>{me.firstName} {me.lastName}</div>
            <div className="muted small">{me.email}</div>
          </div>
          <button role="menuitem" style={menuItem} onClick={() => { close(); signOut.mutate(undefined, { onSettled: () => nav('/') }) }}><LogOut size={16} />Sign out</button>
        </>
      )}
    </Menu>
  )
}

export function CustomerLayout() {
  const loc = useLocation()
  const outlet = useOutlet()
  const idx = stepIndex(loc.pathname)
  // Remember the last step so the page slides forward or back (derived-state pattern, no ref reads in render).
  const [last, setLast] = useState({ idx, dir: 1 })
  const dir = last.idx !== idx ? (idx >= last.idx ? 1 : -1) : last.dir
  if (last.idx !== idx) setLast({ idx, dir })
  const inFlow = loc.pathname.startsWith('/book/')

  return (
    <>
      <header className="header" style={{ justifyContent: 'space-between' }}>
        <Brand />
        {inFlow ? <Stepper active={idx} /> : loc.pathname === '/cars' ? <TripPill /> : <span />}
        <Member />
      </header>
      <SignInSheet />
      <AnimatePresence mode="wait" custom={dir} initial={false} onExitComplete={() => window.scrollTo({ top: 0 })}>
        <motion.main key={loc.pathname} custom={dir} variants={stepVariants} initial="enter" animate="center" exit="exit">
          {outlet}
        </motion.main>
      </AnimatePresence>
    </>
  )
}

const STAFF_NAV = [
  { to: '/staff/fleet', label: 'Fleet' },
  { to: '/staff/bookings', label: 'Bookings' },
  { to: '/staff/customers', label: 'Customers' },
  { to: '/staff/pricing', label: 'Pricing' },
]

export function StaffLayout() {
  const { data: me, isLoading } = useStaffMe()
  const loc = useLocation()
  if (isLoading) return <div className="page stack gap-20"><Skeleton w={260} h={40} /><Skeleton h={420} r={20} /></div>
  if (!me) return <Navigate to={`/staff/login?next=${encodeURIComponent(loc.pathname)}`} replace />
  return (
    <BranchProvider me={me}>
      <StaffShell />
    </BranchProvider>
  )
}

function StaffShell() {
  const { data: me } = useStaffMe()
  const { branch, setBranch } = useBranch()
  const signOut = useSignOut()
  const nav = useNavigate()
  const loc = useLocation()
  const outlet = useOutlet()
  const section = loc.pathname.split('/')[2]
  return (
    <>
      <header className="header">
        <Brand to="/staff/fleet" />
        <LayoutGroup id="staff-nav">
          <nav className="nav" aria-label="Staff">
            {STAFF_NAV.map((n) => (
              <NavLink key={n.to} to={n.to}>
                {({ isActive }) => (
                  <>
                    {isActive && <motion.span layoutId="nav-pill" className="nav-pill" transition={spring} />}
                    {n.label}
                  </>
                )}
              </NavLink>
            ))}
          </nav>
        </LayoutGroup>
        <div className="row gap-12" style={{ marginLeft: 'auto', fontSize: 14, fontWeight: 600 }}>
          <label className="row gap-8" style={{ height: 40, padding: '0 12px', borderRadius: 999, border: '1.5px solid var(--line)', background: 'var(--surface)' }}>
            <MapPin size={16} strokeWidth={2} color="var(--accent)" />
            <span className="sr-only">Branch</span>
            <select value={branch.code} onChange={(e) => setBranch(e.target.value)} style={{ border: 0, background: 'transparent', fontWeight: 600, outline: 0, cursor: 'pointer' }}>
              {me!.branches.map((b) => <option key={b.code} value={b.code}>{b.name}</option>)}
            </select>
          </label>
          <Menu label="Account" trigger={<span style={{ display: 'grid', placeItems: 'center', width: 36, height: 36, borderRadius: '50%', background: 'var(--sand)', fontSize: 13 }}>{me!.initials}</span>}>
            {(close) => (
              <>
                <div style={{ padding: '8px 12px 10px' }}>
                  <div style={{ fontWeight: 700 }}>{me!.name}</div>
                  <div className="muted small" style={{ textTransform: 'capitalize' }}>{me!.role}</div>
                </div>
                <button role="menuitem" style={menuItem} onClick={() => { close(); signOut.mutate(undefined, { onSettled: () => nav('/staff/login') }) }}><LogOut size={16} />Sign out</button>
              </>
            )}
          </Menu>
        </div>
      </header>
      <AnimatePresence mode="wait" initial={false} onExitComplete={() => window.scrollTo({ top: 0 })}>
        {/* Keyed by branch too, so switching branch replays the entrance. */}
        <motion.main key={`${branch.code}:${section}${loc.pathname.split('/').length > 3 ? ':detail' : ''}`} initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0, transition: spring }} exit={{ opacity: 0, y: -6, transition: { duration: 0.15 } }}>
          {outlet}
        </motion.main>
      </AnimatePresence>
    </>
  )
}
