import { AnimatePresence, motion } from 'motion/react'
import { CircleCheck } from 'lucide-react'
import type { ReactNode } from 'react'
import type { Quote } from '../api/types'
import { fmtDateTime } from '../lib/format'
import { spring, springFast } from '../lib/motion'
import { Notice, PriceLines, StickyCta, TotalRow } from './ui'

export function PricePanel({ quote, fetching, header, footer, title = 'What you’ll pay' }: { quote: Quote | undefined; fetching?: boolean; header?: ReactNode; footer?: ReactNode; title?: string }) {
  return (
    <motion.aside className="card sticky price-panel" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ ...spring, delay: 0.05 }} aria-label="Price">
      {header}
      <div className="row between">
        <h2 className="h3">{title}</h2>
        <AnimatePresence>
          {fetching && <motion.span className="muted small" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={springFast}>Updating…</motion.span>}
        </AnimatePresence>
      </div>
      {/* Customers only see plug-ins that changed the price; staff see skipped ones in the simulator. */}
      <div className="price-lines">
        <PriceLines lines={quote?.lines.filter((l) => l.kind !== 'skipped')} />
      </div>
      <TotalRow label="Total" value={quote?.total} stale={fetching} />
      {quote && (
        <Notice tone="green" icon={<CircleCheck size={18} strokeWidth={2} />}>
          <strong>Nothing to pay today.</strong> Cancel for free until {fmtDateTime(quote.freeCancelUntil)}.
        </Notice>
      )}
      {footer && <StickyCta total={quote?.total}>{footer}</StickyCta>}
    </motion.aside>
  )
}
