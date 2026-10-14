import { AnimatePresence, LayoutGroup, motion } from 'motion/react'
import { Check, ChevronDown, LogOut, MapPin, Search, Star } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Link, Navigate, NavLink, useLocation, useNavigate, useOutlet } from 'react-router'
import { SignInSheet } from './components/SignIn'
import { Brand, Button, PillSelect, Skeleton, Tag } from './components/ui'
import { fmtDay } from './lib/format'
import { pageVariants, spring, springFast, stepVariants } from './lib/motion'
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
      <ol className="seg seg-sm" aria-label="Booking steps">
        {STEPS.map((s, i) => {
          const done = i < active
          const cur = i === active
          return (
            <li key={s.label}>
              <Link to={done ? s.path : '#'} aria-current={cur ? 'step' : undefined} aria-disabled={!done && !cur ? true : undefined} tabIndex={done ? 0 : -1} onClick={(e) => !done && e.preventDefault()}
                className="seg-item" data-on={cur} data-done={done}>
                {cur && <motion.span layoutId="thumb" className="seg-thumb" transition={spring} />}
                <AnimatePresence initial={false}>
                  {done && (
                    <motion.span initial={{ width: 0, opacity: 0 }} animate={{ width: 14, opacity: 1 }} exit={{ width: 0, opacity: 0 }} transition={springFast} style={{ display: 'grid', overflow: 'hidden' }}>
                      <Check size={14} strokeWidth={2.5} />
                    </motion.span>
                  )}
                </AnimatePresence>
                <span className="seg-label">{s.label}</span>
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
    <div className="row gap-8" style={{ height: 'var(--h-md)', padding: '0 4px 0 16px', borderRadius: 'var(--r-pill)', fontSize: 14, width: 'fit-content', margin: '0 auto', whiteSpace: 'nowrap', background: 'var(--surface)', border: 'var(--bw) solid var(--line)' }}>
      <span className="wide-only" style={{ fontWeight: 600 }}>{t.pickup} → {t.dropoff}</span>
      <span className="muted wide-only">·</span>
      <span className="tab">{fmtDay(t.from)} – {fmtDay(t.to)}</span>
      <span className="muted wide-only">·</span>
      <span className="wide-only">Age {t.driverAge}{t.driverAge >= 30 ? '+' : ''}</span>
      <button type="button" aria-label="Edit trip" onClick={() => nav('/')} className="icon-btn icon-btn-accent">
        <Search size={16} strokeWidth={2} />
      </button>
    </div>
  )
}

/** A small menu anchored to its trigger: it grows out of the button and closes the same way. */
function Menu({ trigger, label, children }: { trigger: ReactNode; label: string; children: (close: () => void) => ReactNode }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  const button = useRef<HTMLButtonElement>(null)
  useEffect(() => {
    if (!open) return
    ref.current?.querySelector<HTMLElement>('[role="menuitem"]')?.focus()
    const onDown = (e: PointerEvent) => !ref.current?.contains(e.target as Node) && setOpen(false)
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return
      setOpen(false)
      button.current?.focus()
    }
    window.addEventListener('pointerdown', onDown)
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('pointerdown', onDown)
      window.removeEventListener('keydown', onKey)
    }
  }, [open])
  return (
    <div ref={ref} style={{ position: 'relative' }}>
      <button ref={button} type="button" aria-haspopup="menu" aria-expanded={open} aria-label={label} onClick={() => setOpen((o) => !o)} className="menu-trigger">
        {trigger}
        <ChevronDown size={16} />
      </button>
      <AnimatePresence>
        {open && (
          <motion.div role="menu" initial={{ opacity: 0, scale: 0.94, y: -4 }} animate={{ opacity: 1, scale: 1, y: 0 }} exit={{ opacity: 0, scale: 0.94, y: -4 }} transition={springFast} className="card menu">
            {children(() => setOpen(false))}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}

function Member() {
  const { data: me, isLoading } = useMe()
  const prompt = useSignInPrompt()
  const signOut = useSignOut()
  const nav = useNavigate()
  if (isLoading) return <Skeleton w={112} h={40} r="var(--r-pill)" />
  if (!me) return <Button variant="secondary" size="sm" onClick={() => prompt.request()}>Sign in</Button>
  return (
    <Menu label="Account" trigger={<><Tag tone={me.tier === 'gold' ? 'gold' : me.tier === 'silver' ? 'quiet' : 'blue'} icon={<Star size={12} strokeWidth={2} />}>{tierName(me.tier)}</Tag>{me.firstName}</>}>
      {(close) => (
        <>
          <div className="menu-head">
            <div className="title">{me.firstName} {me.lastName}</div>
            <div className="detail muted">{me.email}</div>
          </div>
          <button type="button" role="menuitem" className="menu-item" onClick={() => { close(); signOut.mutate(undefined, { onSettled: () => nav('/') }) }}><LogOut size={16} />Sign out</button>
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
      <header className="header header-3">
        <Brand />
        <div className="header-mid">{inFlow ? <Stepper active={idx} /> : loc.pathname === '/cars' ? <TripPill /> : null}</div>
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
  if (isLoading) return <div className="page stack gap-20"><Skeleton w={260} h={40} /><Skeleton h={420} r="var(--r-card)" /></div>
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
      <header className="header header-staff">
        <Brand to="/staff/fleet" />
        <LayoutGroup id="staff-nav">
          <nav className="nav seg" aria-label="Staff">
            {STAFF_NAV.map((n) => {
              const on = loc.pathname.startsWith(n.to)
              return (
                <NavLink key={n.to} to={n.to} className="seg-item" data-on={on}>
                  {on && <motion.span layoutId="thumb" className="seg-thumb" transition={spring} />}
                  {n.label}
                </NavLink>
              )
            })}
          </nav>
        </LayoutGroup>
        <div className="row gap-12" style={{ marginLeft: 'auto' }}>
          <PillSelect label="Branch" icon={<MapPin size={16} strokeWidth={2} />} value={branch.code} onChange={setBranch} options={me!.branches.map((b) => [b.code, b.name])} />
          <Menu label="Account" trigger={<span className="avatar">{me!.initials}</span>}>
            {(close) => (
              <>
                <div className="menu-head">
                  <div className="title">{me!.name}</div>
                  <div className="detail muted" style={{ textTransform: 'capitalize' }}>{me!.role}</div>
                </div>
                <button type="button" role="menuitem" className="menu-item" onClick={() => { close(); signOut.mutate(undefined, { onSettled: () => nav('/staff/login') }) }}><LogOut size={16} />Sign out</button>
              </>
            )}
          </Menu>
        </div>
      </header>
      <AnimatePresence mode="wait" initial={false} onExitComplete={() => window.scrollTo({ top: 0 })}>
        {/* Keyed by branch too, so switching branch replays the entrance. */}
        <motion.main key={`${branch.code}:${section}${loc.pathname.split('/').length > 3 ? ':detail' : ''}`} variants={pageVariants} initial="enter" animate="center" exit="exit">
          {outlet}
        </motion.main>
      </AnimatePresence>
    </>
  )
}
