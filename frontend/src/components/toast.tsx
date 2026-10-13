import { AnimatePresence, motion } from 'motion/react'
import { CircleCheck, CircleAlert } from 'lucide-react'
import { createContext, useCallback, useContext, useRef, useState, type ReactNode } from 'react'
import { spring } from '../lib/motion'

type Toast = { id: number; text: string; tone: 'ok' | 'error' }
const Ctx = createContext<(text: string, tone?: Toast['tone']) => void>(() => {})

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<Toast | null>(null)
  const timer = useRef<number | undefined>(undefined)
  const show = useCallback((text: string, tone: Toast['tone'] = 'ok') => {
    window.clearTimeout(timer.current)
    setToast({ id: Date.now(), text, tone })
    timer.current = window.setTimeout(() => setToast(null), 3200)
  }, [])
  return (
    <Ctx.Provider value={show}>
      {children}
      <AnimatePresence>
        {toast && (
          <motion.div
            key={toast.id}
            className="toast"
            role="status"
            initial={{ opacity: 0, y: 24, x: '-50%', scale: 0.96 }}
            animate={{ opacity: 1, y: 0, x: '-50%', scale: 1 }}
            exit={{ opacity: 0, y: 24, x: '-50%', scale: 0.96 }}
            transition={spring}
          >
            {toast.tone === 'ok' ? <CircleCheck size={18} /> : <CircleAlert size={18} />}
            {toast.text}
          </motion.div>
        )}
      </AnimatePresence>
    </Ctx.Provider>
  )
}

export const useToast = () => useContext(Ctx)
