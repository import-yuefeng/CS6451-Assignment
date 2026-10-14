import { useMutation } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { ArrowLeft, ArrowRight, Calendar, Clock, FileUp, LogIn, Plus, ShieldCheck, UserPlus } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { ApiError } from '../../api/client'
import { checkEligibility, uploadLicense } from '../../api/endpoints'
import { useCatalog, useQuote } from '../../api/hooks'
import type { Driver, EligibilityCheck, EligibilityResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, CheckRow, Field, IconTile, LiveTag, Notice, Skeleton, StickyCta, Tag } from '../../components/ui'
import { eurShort, fmtDateTime } from '../../lib/format'
import { collapse, fadeUp, spring, springFast, stagger } from '../../lib/motion'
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
  const catalog = useCatalog()
  // Same request as the price panel on the other steps, so this reads the cached quote.
  const quote = useQuote(draft.classId ? { trip: draft.trip, classId: draft.classId, protectionId: draft.protectionId, addonIds: [...draft.addonIds].sort() } : null)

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

  const extraDriver = catalog.data?.addons.find((a) => a.id === 'extra_driver')
  const hasExtraDriver = draft.addonIds.includes('extra_driver')

  return (
    <div className="page split">
      <AnimatePresence mode="wait" initial={false}>
        {showFixes && result && !result.eligible ? (
          <motion.div key="fix" className="stack gap-20" initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 24, transition: springFast }} transition={spring}>
            {result.heldUntil && <span style={{ alignSelf: 'flex-start' }}><Tag tone="gold" icon={<Clock size={12} />}>Your car is held until {fmtDateTime(result.heldUntil)}</Tag></span>}
            <div>
              <h1 className="h1">{result.headline}</h1>
              <p className="lede">{result.explanation}</p>
            </div>
            <motion.div className="stack gap-12" variants={stagger(0.05)} initial="hidden" animate="show">
              {result.fixes?.map((f, i) => (
                <motion.div key={f.id} variants={fadeUp} className="choice" data-on={i === 0 || undefined} style={{ flexDirection: 'row', alignItems: 'center', gap: 16, cursor: 'default' }}>
                  <div className="grow">
                    <div className="title">{f.label}</div>
                    <div className="detail">{f.description}</div>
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
                <motion.div key="bar" {...collapse}>
                  <div className="progress" role="progressbar" aria-label="Checking your license"><span /></div>
                </motion.div>
              )}
              {upload.error && <Notice key="err" tone="red">{upload.error instanceof ApiError ? Object.values(upload.error.fields)[0] ?? upload.error.message : (upload.error as Error).message}</Notice>}
            </AnimatePresence>
            <Button variant="ghost" icon={<ArrowLeft size={16} />} onClick={() => setShowFixes(false)} style={{ alignSelf: 'flex-start' }}>Edit driver details</Button>
          </motion.div>
        ) : (
          <motion.div key="form" className="stack gap-24" initial={{ opacity: 0, x: -24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -24, transition: springFast }} transition={spring}>
            <div>
              <h1 className="h1">Who’s driving?</h1>
              <p className="lede">We check the license, age and rental history before you reserve, so there are no surprises at the counter.</p>
            </div>
            {me === undefined ? <Skeleton h={320} r="var(--r-card)" /> : me === null ? (
              <motion.div className="card stack gap-16" style={{ alignItems: 'flex-start' }} initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={spring}>
                <h2 className="h3">Sign in to continue</h2>
                <p className="body">We’ll fill in your saved driver details and check the card for the {quote.data ? `${eurShort(quote.data.cardHold)} ` : ''}hold. Your car and extras are kept.</p>
                <Button icon={<LogIn size={16} />} onClick={() => prompt.request()}>Sign in</Button>
              </motion.div>
            ) : (
            <form className="card stack gap-16" onSubmit={(e) => { e.preventDefault(); runCheck() }} noValidate>
              <h2 className="h3">Main driver</h2>
              <div className="row-fields">
                <Field label="First name" value={d.firstName} onChange={(e) => set({ firstName: e.target.value })} error={errors.firstName} autoComplete="given-name" />
                <Field label="Last name" value={d.lastName} onChange={(e) => set({ lastName: e.target.value })} error={errors.lastName} autoComplete="family-name" />
              </div>
              <div className="row-fields">
                <Field label="Date of birth" type="date" icon={<Calendar size={18} />} value={d.dateOfBirth} onChange={(e) => set({ dateOfBirth: e.target.value })} error={errors.dateOfBirth} hint="Drivers must be 21+. Under 25 pays €25 a day." />
                <Field label="Phone" type="tel" value={d.phone} onChange={(e) => set({ phone: e.target.value })} error={errors.phone} autoComplete="tel" />
              </div>
              <div className="row-fields">
                <Field label="License number" value={d.licenseNumber} onChange={(e) => set({ licenseNumber: e.target.value })} error={errors.licenseNumber} />
                <Field label="Issued in" value={d.licenseRegion} onChange={(e) => set({ licenseRegion: e.target.value })} error={errors.licenseRegion} />
                <Field label="Expires" type="month" icon={<Calendar size={18} />} value={d.licenseExpiry} onChange={(e) => set({ licenseExpiry: e.target.value })} error={errors.licenseExpiry} />
              </div>
              <button type="submit" hidden />
            </form>
            )}
            <div className="card-sm row gap-16">
              <IconTile on={hasExtraDriver}><UserPlus size={18} /></IconTile>
              <div className="grow">
                <div className="title">Add another driver</div>
                <div className="detail">{extraDriver ? `${eurShort(extraDriver.perDay)} /day. ` : ''}They go through the same checks.</div>
              </div>
              <Button variant="secondary" size="sm" icon={hasExtraDriver ? undefined : <Plus size={16} />} onClick={() => { dispatch({ type: 'toggleAddon', id: 'extra_driver' }); toast(hasExtraDriver ? 'Additional driver removed' : `Additional driver added${extraDriver ? ` · ${eurShort(extraDriver.perDay)} /day` : ''}`) }}>
                {hasExtraDriver ? 'Remove' : 'Add driver'}
              </Button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      <aside className="stack gap-16 sticky">
        <motion.div className="card stack gap-8" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay: 0.05 }}>
          <div className="row between" style={{ minHeight: 24 }}>
            <h2 className="h3">Your checks</h2>
            {result && (
              <LiveTag id={String(result.eligible)} tone={result.eligible ? 'green' : 'red'} icon={result.eligible ? <ShieldCheck size={12} /> : undefined}>
                {result.eligible ? 'All clear' : 'Needs attention'}
              </LiveTag>
            )}
          </div>
          <ul className="list">
            {PENDING.map((p, i) => {
              const r = result?.checks.find((c) => c.id === p.id)
              const status = check.isPending ? 'pending' : r?.status ?? 'idle'
              return <CheckRow key={p.id + status} title={p.title} status={status} detail={status === 'idle' ? 'Checked when you continue' : r?.detail ?? 'Checking…'} delay={check.isPending ? 0 : i * 0.08} />
            })}
          </ul>
          <p className="fine" style={{ marginTop: 8 }}>We only use these details to decide if you can rent. They’re never used for marketing.</p>
        </motion.div>
        <StickyCta>
        <AnimatePresence mode="wait" initial={false}>
          {result?.eligible ? (
            <motion.div key="go" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ ...spring, delay: 0.35 }}>
              <Button size="lg" full onClick={() => nav('/book/review')} trail={<ArrowRight size={18} strokeWidth={2} />}>Review your booking</Button>
            </motion.div>
          ) : (
            <motion.div key="check" exit={{ opacity: 0 }} transition={springFast}>
              <Button size="lg" full loading={check.isPending} onClick={runCheck} icon={<ShieldCheck size={18} />}>{result && !result.eligible ? 'Check again' : 'Check driver'}</Button>
            </motion.div>
          )}
        </AnimatePresence>
        </StickyCta>
      </aside>
    </div>
  )
}
