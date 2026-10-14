import type { Transition, Variants } from 'motion/react'

// Every animation in the app uses one of these. Critically damped by default (no overshoot);
// springPop is the one bounce, kept for the moment something is confirmed (a tick, a status change).
export const spring: Transition = { type: 'spring', bounce: 0, duration: 0.4 }
export const springFast: Transition = { type: 'spring', bounce: 0, duration: 0.28 }
export const springSheet: Transition = { type: 'spring', bounce: 0.12, duration: 0.38 }
export const springPop: Transition = { type: 'spring', bounce: 0.3, duration: 0.4 }

export const tap = { scale: 0.97 }
export const hoverLift = { y: -2, boxShadow: 'var(--shadow-lift)' }

/** A value that swaps in place (tag, tick, icon). */
export const pop = { initial: { scale: 0.6, opacity: 0 }, animate: { scale: 1, opacity: 1 }, exit: { scale: 0.6, opacity: 0 }, transition: springPop }
/** A row that opens and closes in the flow. */
export const collapse = { initial: { opacity: 0, height: 0 }, animate: { opacity: 1, height: 'auto' }, exit: { opacity: 0, height: 0 }, transition: spring, style: { overflow: 'hidden' } }
/** Text that is replaced by the next value. */
export const swap = { initial: { opacity: 0, y: -6 }, animate: { opacity: 1, y: 0 }, exit: { opacity: 0, y: 6 }, transition: springFast }

// Booking steps slide in the direction of travel. The old page gets out of the way quickly so the new one isn't kept waiting.
export const stepVariants: Variants = {
  enter: (dir: number) => ({ opacity: 0, x: dir * 24 }),
  center: { opacity: 1, x: 0, transition: spring },
  exit: (dir: number) => ({ opacity: 0, x: dir * -12, transition: { duration: 0.12, ease: 'easeIn' } }),
}

export const pageVariants: Variants = {
  enter: { opacity: 0, y: 12 },
  center: { opacity: 1, y: 0, transition: spring },
  exit: { opacity: 0, transition: { duration: 0.12, ease: 'easeIn' } },
}

export const fadeUp: Variants = {
  hidden: { opacity: 0, y: 12 },
  show: { opacity: 1, y: 0, transition: spring },
}

export const stagger = (delay = 0): Variants => ({
  hidden: {},
  show: { transition: { staggerChildren: 0.05, delayChildren: delay } },
})

/** Delay for the nth row of a list, capped so long lists don't keep the last rows waiting. */
export const rowDelay = (i: number) => Math.min(i, 8) * 0.03
