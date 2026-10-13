import { motion } from 'motion/react'
import { CircleCheck } from 'lucide-react'
import type { ReactNode } from 'react'
import type { Quote } from '../api/types'
import { fmtDateTime } from '../lib/format'
import { spring } from '../lib/motion'
import { AnimatedMoney, PriceLines } from './ui'

export function PricePanel({ quote, fetching, header, footer, title = 'What you’ll pay' }: { quote: Quote | undefined; fetching?: boolean; header?: ReactNode; footer?: ReactNode; title?: string }) {
  return (
    <motion.aside className="card stack gap-14 sticky" style={{ maxHeight: 'calc(100vh - 104px)', overflowY: 'auto' }} initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay: 0.08 }} aria-label="Price">
      {header}
      <div className="row between">
        <h2 style={{ margin: 0, fontSize: 15, fontWeight: 700 }}>{title}</h2>
        {fetching && <motion.span className="muted small" initial={{ opacity: 0 }} animate={{ opacity: 1 }}>Updating…</motion.span>}
      </div>
      {/* Customers only see plug-ins that changed the price; staff see skipped ones in the simulator. */}
      <PriceLines lines={quote?.lines.filter((l) => l.kind !== 'skipped')} loading={fetching} />
      <div className="total-row" style={{ paddingTop: 0 }}>
        <span style={{ fontSize: 16, fontWeight: 700 }}>Total</span>
        {quote ? <AnimatedMoney value={quote.total} className="total-amt" /> : <span className="total-amt muted">—</span>}
      </div>
      {quote && (
        <div className="notice notice-green" style={{ padding: 12, fontSize: 13 }}>
          <CircleCheck size={16} strokeWidth={2} />
          <span>
            <strong>Nothing to pay today.</strong> Cancel for free until {fmtDateTime(quote.freeCancelUntil)}.
          </span>
        </div>
      )}
      {footer}
    </motion.aside>
  )
}
