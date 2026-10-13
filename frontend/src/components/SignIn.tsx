import { AnimatePresence, motion } from 'motion/react'
import { KeyRound, Mail } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { ApiError } from '../api/client'
import type { Role } from '../api/types'
import { springFast } from '../lib/motion'
import { useSignIn, useSignInPrompt } from '../state/session'
import { Button, Field, Notice, Sheet } from './ui'

const MOCKS = import.meta.env.VITE_USE_MOCKS === 'true'

/** Email + password form. `accept` lists the roles this surface allows (customer site vs staff console). */
export function SignInForm({ accept, onDone, demo }: { accept: Role[]; onDone: (role: Role) => void; demo: { email: string; label: string }[] }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [wrongRole, setWrongRole] = useState('')
  const signIn = useSignIn()
  const fields = signIn.error instanceof ApiError ? signIn.error.fields : {}

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setWrongRole('')
    signIn.mutate(
      { email, password },
      {
        onSuccess: ({ role }) => {
          if (accept.includes(role)) onDone(role)
          else setWrongRole(role === 'customer' ? 'That’s a customer account. Use it on the booking site.' : 'That’s a staff account. Sign in at /staff instead.')
        },
      },
    )
  }

  const generic = signIn.error && !Object.keys(fields).length ? signIn.error.message : wrongRole

  return (
    <form className="stack gap-16" onSubmit={submit} noValidate>
      <Field label="Email" type="email" autoComplete="username" icon={<Mail size={17} />} value={email} onChange={(e) => setEmail(e.target.value)} error={fields.email} autoFocus />
      <Field label="Password" type="password" autoComplete="current-password" icon={<KeyRound size={17} />} value={password} onChange={(e) => setPassword(e.target.value)} error={fields.password} />
      <AnimatePresence>{generic && <Notice tone="red">{generic}</Notice>}</AnimatePresence>
      <Button type="submit" size="lg" full loading={signIn.isPending}>Sign in</Button>
      {MOCKS && (
        <div className="inset stack gap-8" style={{ padding: 14, fontSize: 13 }}>
          <span className="cap">Demo accounts · password roam-demo</span>
          {demo.map((d) => (
            <motion.button key={d.email} type="button" whileTap={{ scale: 0.98 }} transition={springFast} onClick={() => { setEmail(d.email); setPassword('roam-demo') }}
              className="row between" style={{ border: 0, background: 'var(--surface)', borderRadius: 10, padding: '8px 12px', cursor: 'pointer', fontSize: 13 }}>
              <span style={{ fontWeight: 600 }}>{d.email}</span>
              <span className="muted">{d.label}</span>
            </motion.button>
          ))}
        </div>
      )}
    </form>
  )
}

export const CUSTOMER_DEMOS = [
  { email: 'jordan@roam.test', label: 'Gold · all checks pass' },
  { email: 'priya@roam.test', label: 'Silver · license expired' },
]

export const STAFF_DEMOS = [
  { email: 'ana@roam.test', label: 'Staff · FRA, MUC' },
  { email: 'lena@roam.test', label: 'Manager · all branches' },
]

/** The customer sign-in sheet, opened by useSignInPrompt().request(). */
export function SignInSheet() {
  const prompt = useSignInPrompt()
  return (
    <Sheet open={prompt.open} onClose={() => prompt.close(false)} title="Sign in">
      <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>{prompt.reason ?? 'Sign in to see your member price and manage your bookings.'}</p>
      <SignInForm accept={['customer']} onDone={() => prompt.close(true)} demo={CUSTOMER_DEMOS} />
    </Sheet>
  )
}
