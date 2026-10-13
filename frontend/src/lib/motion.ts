import type { Transition, Variants } from 'motion/react'

// Critically damped by default (no overshoot). Bounce only after a gesture that carried momentum.
export const spring: Transition = { type: 'spring', bounce: 0, duration: 0.4 }
export const springFast: Transition = { type: 'spring', bounce: 0, duration: 0.28 }
export const springSheet: Transition = { type: 'spring', bounce: 0.12, duration: 0.38 }
export const springThrow: Transition = { type: 'spring', bounce: 0.22, duration: 0.45 }

export const press = { whileTap: { scale: 0.97 }, transition: springFast }

// Booking steps slide in the direction of travel and leave the way they came.
export const stepVariants: Variants = {
  enter: (dir: number) => ({ opacity: 0, x: dir * 48 }),
  center: { opacity: 1, x: 0, transition: spring },
  exit: (dir: number) => ({ opacity: 0, x: dir * -48, transition: springFast }),
}

export const fadeUp: Variants = {
  hidden: { opacity: 0, y: 14 },
  show: { opacity: 1, y: 0, transition: spring },
}

export const stagger = (each = 0.05, delay = 0): Variants => ({
  hidden: {},
  show: { transition: { staggerChildren: each, delayChildren: delay } },
})
