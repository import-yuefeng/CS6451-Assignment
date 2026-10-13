import { useMutation } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { ArrowLeft, ArrowRight, Calendar, Clock, FileUp, LogIn, Plus, ShieldCheck, UserPlus } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { checkEligibility, uploadLicense } from '../../api/endpoints'
import type { Driver, EligibilityCheck, EligibilityResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, CheckRow, Field, Notice, Skeleton, Tag } from '../../components/ui'
import { fmtDateTime } from '../../lib/format'
import { fadeUp, spring, stagger } from '../../lib/motion'
import { EMPTY_DRIVER, useDraft } from '../../state/draft'
import { useMe, useSignInPrompt } from '../../state/session'

const PENDING: Pick<EligibilityCheck, 'id' | 'title'>[] = [
  { id: 'age', title: 'Age' },
  { id: 'license', title: 'Driver’s license' },
  { id: 'history', title: 'Rental history' },
  { id: 'payment', title: 'Payment card' },
]

export default function DriverPage() {
  const [draft, dispatch] = useDraft()
  const nav = useNavigate()
  const toast = useToast()
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [result, setResult] = useState<EligibilityResponse | null>(null)
  const [showFixes, setShowFixes] = useState(false)
  const { data: me } = useMe()
  const prompt = useSignInPrompt()
  const fileInput = useRef<HTMLInputElement>(null)

  // Prefill from the saved profile once, if the customer hasn't typed anything yet.
  useEffect(() => {
    if (me && !draft.driver.firstName && !draft.driver.licenseNumber) dispatch({ type: 'driver', driver: me.driver })
  }, [me, draft.driver.firstName, draft.driver.licenseNumber, dispatch])

  const check = useMutation({
    mutationFn: (driver?: Driver) => checkEligibility(driver ?? draft.driver, draft.trip),
    onMutate: () => {
      setResult(null)
      setErrors({})
    },
    onSuccess: (r) => {
      setResult(r)
      // Let the results land before we swap the page to the fix-it view.
      if (!r.eligible) window.setTimeout(() => setShowFixes(true), 900)
    },
    onError: (e) => {
      if (e instanceof ApiError && Object.keys(e.fields).length) setErrors(e.fields)
      else if (!(e instanceof ApiError && e.status === 401)) toast((e as Error).message, 'error')
    },
  })

  const upload = useMutation({
    mutationFn: (file: File) => uploadLicense(file, draft.driver.licenseNumber),
    onSuccess: (r) => {
      const driver = { ...draft.driver, licenseNumber: r.licenseNumber, licenseRegion: r.licenseRegion, licenseExpiry: r.licenseExpiry }
      dispatch({ type: 'driver', driver })
      toast(r.status === 'verified' ? `License verified · valid until ${r.licenseExpiry}` : 'Thanks, we’re checking your license.')
      setShowFixes(false)
      // Run the checks again with the renewed license; the panel animates from fail to pass.
      check.mutate(driver)
    },
  })

  const runCheck = async () => {
    if (!me && !(await prompt.request('Sign in so we can check the driver and hold the card.'))) return
    check.mutate(undefined)
  }

  const onFix = (id: string) => {
    if (id === 'upload_license') fileInput.current?.click()
    else if (id === 'call') toast('Calling support…')
    else {
      // Someone else drives: clear the driver so they can type the new person in.
      dispatch({ type: 'driver', driver: EMPTY_DRIVER })
      setResult(null)
      setShowFixes(false)
    }
  }

  if (!draft.classId) return <Navigate to="/cars" replace />

  const d = draft.driver
  const set = (patch: Partial<Driver>) => {
    dispatch({ type: 'driver', driver: patch })
    setResult(null)
    setErrors((e) => {
      const n = { ...e }
      for (const k of Object.keys(patch)) delete n[k]
      return n
    })
  }

  return (
    <div className="page split">
      <AnimatePresence mode="wait" initial={false}>
        {showFixes && result && !result.eligible ? (
          <motion.div key="fix" className="stack gap-20" initial={{ opacity: 0, x: 40 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 40 }} transition={spring}>
            {result.heldUntil && <span style={{ alignSelf: 'flex-start' }}><Tag tone="gold" icon={<Clock size={13} />}>Your car is held until {fmtDateTime(result.heldUntil)}</Tag></span>}
            <h1 className="h1">{result.headline}</h1>
            <p className="lede" style={{ fontSize: 17, maxWidth: 640, margin: 0 }}>{result.explanation}</p>
            <motion.div className="stack gap-12" variants={stagger(0.07, 0.1)} initial="hidden" animate="show">
              {result.fixes?.map((f, i) => (
                <motion.div key={f.id} variants={fadeUp} className="row gap-16" style={{ padding: '18px 20px', borderRadius: 16, background: 'var(--surface)', border: `1.5px solid ${i === 0 ? 'var(--accent)' : 'var(--line)'}` }}>
                  <div className="grow">
                    <div style={{ fontSize: 16, fontWeight: 700 }}>{f.label}</div>
                    <div className="ink2" style={{ fontSize: 14, lineHeight: 1.45, marginTop: 4 }}>{f.description}</div>
                  </div>
                  <Button variant={i === 0 ? 'primary' : 'secondary'} size="sm" loading={f.id === 'upload_license' && upload.isPending} icon={f.id === 'upload_license' ? <FileUp size={16} /> : undefined} onClick={() => onFix(f.id)}>
                    {f.id === 'upload_license' && upload.isPending ? 'Checking…' : f.cta}
                  </Button>
                </motion.div>
              ))}
            </motion.div>
            <input ref={fileInput} type="file" accept="image/jpeg,image/png,image/heic,image/webp,application/pdf" hidden onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = '' }} />
            <AnimatePresence>
              {upload.isPending && (
                <motion.div initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }} style={{ overflow: 'hidden' }}>
                  <div style={{ height: 4, borderRadius: 2, background: 'var(--line)', overflow: 'hidden' }}>
                    <motion.div style={{ width: '40%', height: '100%', background: 'var(--accent)', borderRadius: 2 }} animate={{ x: ['-100%', '250%'] }} transition={{ duration: 1.1, repeat: Infinity, ease: 'easeInOut' }} />
                  </div>
                </motion.div>
              )}
              {upload.error && <Notice tone="red">{upload.error instanceof ApiError ? Object.values(upload.error.fields)[0] ?? upload.error.message : (upload.error as Error).message}</Notice>}
            </AnimatePresence>
            <Button variant="ghost" icon={<ArrowLeft size={16} />} onClick={() => setShowFixes(false)} style={{ alignSelf: 'flex-start' }}>Edit driver details</Button>
          </motion.div>
        ) : (
          <motion.div key="form" className="stack gap-28" initial={{ opacity: 0, x: -40 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -40 }} transition={spring}>
            <div>
              <h1 className="h1">Who’s driving?</h1>
              <p className="lede">We check the license, age and rental history before you reserve, so there are no surprises at the counter.</p>
            </div>
            {me === undefined ? <Skeleton h={320} r={20} /> : me === null ? (
              <motion.div className="card stack gap-16" style={{ alignItems: 'flex-start' }} initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={spring}>
                <h2 className="h3">Sign in to continue</h2>
                <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>We’ll fill in your saved driver details and check the card for the €300 hold. Your car and extras are kept.</p>
                <Button icon={<LogIn size={16} />} onClick={() => prompt.request()}>Sign in</Button>
              </motion.div>
            ) : (
            <form className="card stack gap-18" onSubmit={(e) => { e.preventDefault(); runCheck() }} noValidate>
              <h2 className="h3">Main driver</h2>
              <div className="row-fields">
                <Field label="First name" value={d.firstName} onChange={(e) => set({ firstName: e.target.value })} error={errors.firstName} autoComplete="given-name" />
                <Field label="Last name" value={d.lastName} onChange={(e) => set({ lastName: e.target.value })} error={errors.lastName} autoComplete="family-name" />
              </div>
              <div className="row-fields">
                <Field label="Date of birth" type="date" icon={<Calendar size={17} />} value={d.dateOfBirth} onChange={(e) => set({ dateOfBirth: e.target.value })} error={errors.dateOfBirth} hint="Drivers must be 21+. Under 25 pays €25 a day." />
                <Field label="Phone" type="tel" value={d.phone} onChange={(e) => set({ phone: e.target.value })} error={errors.phone} autoComplete="tel" />
              </div>
              <div className="row-fields">
                <Field label="License number" value={d.licenseNumber} onChange={(e) => set({ licenseNumber: e.target.value })} error={errors.licenseNumber} />
                <Field label="Issued in" value={d.licenseRegion} onChange={(e) => set({ licenseRegion: e.target.value })} error={errors.licenseRegion} />
                <Field label="Expires" type="month" icon={<Calendar size={17} />} value={d.licenseExpiry} onChange={(e) => set({ licenseExpiry: e.target.value })} error={errors.licenseExpiry} />
              </div>
              <button type="submit" hidden />
            </form>
            )}
            <div className="card-sm row gap-16" style={{ padding: 18 }}>
              <span style={{ display: 'grid', placeItems: 'center', width: 44, height: 44, borderRadius: 12, background: 'var(--sand)', color: 'var(--ink-2)' }}><UserPlus size={20} /></span>
              <div className="grow">
                <div style={{ fontSize: 15, fontWeight: 700 }}>Add another driver</div>
                <div className="ink2 small">€15 a day. They go through the same checks.</div>
              </div>
              <Button variant="secondary" size="sm" icon={<Plus size={16} />} onClick={() => { dispatch({ type: 'toggleAddon', id: 'extra_driver' }); toast(draft.addonIds.includes('extra_driver') ? 'Additional driver removed' : 'Additional driver added · €15 a day') }}>
                {draft.addonIds.includes('extra_driver') ? 'Remove' : 'Add driver'}
              </Button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      <aside className="stack gap-16 sticky">
        <motion.div className="card" initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay: 0.08 }}>
          <div className="row between">
            <h2 className="h3">Your checks</h2>
            <AnimatePresence mode="wait">
              {result && (
                <motion.span key={String(result.eligible)} initial={{ opacity: 0, scale: 0.8 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.8 }} transition={{ type: 'spring', bounce: 0.4, duration: 0.45, delay: 0.5 }}>
                  {result.eligible ? <Tag tone="green" icon={<ShieldCheck size={14} />}>All clear</Tag> : <Tag tone="red">Needs attention</Tag>}
                </motion.span>
              )}
            </AnimatePresence>
          </div>
          <ul style={{ listStyle: 'none', margin: '8px 0 0', padding: 0 }}>
            {PENDING.map((p, i) => {
              const r = result?.checks.find((c) => c.id === p.id)
              const status = check.isPending ? 'pending' : r?.status
              if (!status)
                return (
                  <li key={p.id} className="row gap-14 divider" style={{ padding: '14px 0' }}>
                    <span style={{ width: 36, height: 36, borderRadius: '50%', border: '2px dashed var(--line)', flexShrink: 0 }} />
                    <div>
                      <div style={{ fontSize: 15, fontWeight: 700 }}>{p.title}</div>
                      <div className="muted small">Checked when you continue</div>
                    </div>
                  </li>
                )
              return <CheckRow key={p.id + status} title={p.title} status={status} detail={r?.detail ?? 'Checking…'} delay={check.isPending ? 0 : i * 0.12} />
            })}
          </ul>
          <p className="muted" style={{ margin: '14px 0 0', fontSize: 12, lineHeight: 1.5 }}>We only use these details to decide if you can rent. They’re never used for marketing.</p>
        </motion.div>
        <AnimatePresence mode="wait" initial={false}>
          {result?.eligible ? (
            <motion.div key="go" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ ...spring, delay: 0.55 }}>
              <Button size="lg" full onClick={() => nav('/book/review')} trail={<ArrowRight size={18} strokeWidth={2.25} />}>Review your booking</Button>
            </motion.div>
          ) : (
            <motion.div key="check" exit={{ opacity: 0 }}>
              <Button size="lg" full loading={check.isPending} onClick={runCheck} icon={<ShieldCheck size={18} />}>{result && !result.eligible ? 'Check again' : 'Check driver'}</Button>
            </motion.div>
          )}
        </AnimatePresence>
      </aside>
    </div>
  )
}
