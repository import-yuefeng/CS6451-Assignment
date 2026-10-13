import { motion } from 'motion/react'
import { Navigate, useNavigate, useSearchParams } from 'react-router'
import { SignInForm, STAFF_DEMOS } from '../../components/SignIn'
import { Brand } from '../../components/ui'
import { spring } from '../../lib/motion'
import { useStaffMe } from '../../state/session'

export default function StaffLoginPage() {
  const [params] = useSearchParams()
  const nav = useNavigate()
  const { data: me } = useStaffMe()
  const next = params.get('next')?.startsWith('/staff') ? params.get('next')! : '/staff/fleet'
  if (me) return <Navigate to={next} replace />
  return (
    <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', padding: 24 }}>
      <motion.div className="card stack gap-20" style={{ width: 'min(440px, 100%)', padding: 32 }} initial={{ opacity: 0, y: 24, scale: 0.98 }} animate={{ opacity: 1, y: 0, scale: 1 }} transition={spring}>
        <Brand to="/staff/login" />
        <div>
          <h1 className="h1" style={{ fontSize: 32 }}>Staff console</h1>
          <p className="lede">Sign in with your work account.</p>
        </div>
        <SignInForm accept={['staff', 'manager']} onDone={() => nav(next, { replace: true })} demo={STAFF_DEMOS} />
      </motion.div>
    </div>
  )
}
