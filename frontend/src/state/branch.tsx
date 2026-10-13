import { createContext, useContext, useState, type ReactNode } from 'react'
import type { Location } from '../api/types'
import type { StaffMe } from './session'

// The staff branch is a client-side choice: every staff call sends it as ?location=.
// The server still checks it against StaffMe.branches.
const KEY = 'roam.staff.branch'
const Ctx = createContext<{ branch: Location; setBranch: (code: string) => void } | null>(null)

export function BranchProvider({ me, children }: { me: StaffMe; children: ReactNode }) {
  const [code, setCode] = useState(() => {
    try {
      return localStorage.getItem(KEY) ?? me.defaultBranch
    } catch {
      return me.defaultBranch
    }
  })
  // Fall back if the saved branch isn't one this person may use (e.g. another account signed in).
  const branch = me.branches.find((b) => b.code === code) ?? me.branches.find((b) => b.code === me.defaultBranch) ?? me.branches[0]
  const setBranch = (c: string) => {
    setCode(c)
    try {
      localStorage.setItem(KEY, c)
    } catch {
      /* storage unavailable */
    }
  }
  return <Ctx.Provider value={{ branch, setBranch }}>{children}</Ctx.Provider>
}

export function useBranch() {
  const v = useContext(Ctx)
  if (!v) throw new Error('useBranch outside BranchProvider')
  return v
}
