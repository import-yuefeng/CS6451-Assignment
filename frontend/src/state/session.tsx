import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { ApiError, UNAUTHENTICATED_EVENT } from '../api/client'
import { getMe, getStaffMe, login, logout } from '../api/endpoints'
import type { LoginRequest, Me, StaffMe } from '../api/types'

export const meKey = ['me'] as const
export const staffMeKey = ['staff', 'me'] as const

/** null = signed out (the server said 401). undefined = still loading. */
async function orNull<T>(fn: () => Promise<T>): Promise<T | null> {
  try {
    return await fn()
  } catch (e) {
    if (e instanceof ApiError && (e.status === 401 || e.status === 403)) return null
    throw e
  }
}

export const useMe = () => useQuery({ queryKey: meKey, queryFn: () => orNull(getMe), staleTime: 5 * 60_000, retry: false })
export const useStaffMe = () => useQuery({ queryKey: staffMeKey, queryFn: () => orNull(getStaffMe), staleTime: 5 * 60_000, retry: false })

export function useSignIn() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (body: LoginRequest) => login(body),
    // Prices depend on the loyalty tier, so everything is refetched as the new user.
    onSuccess: () => qc.invalidateQueries(),
  })
}

export function useSignOut() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: logout,
    onSettled: () => {
      qc.clear()
      qc.setQueryData(meKey, null)
      qc.setQueryData(staffMeKey, null)
    },
  })
}

// ---- "please sign in" prompt for the customer side ----
interface SignInPrompt {
  open: boolean
  reason?: string
  /** Ask the customer to sign in; resolves true once they have. */
  request: (reason?: string) => Promise<boolean>
  close: (signedIn: boolean) => void
}

const PromptCtx = createContext<SignInPrompt | null>(null)

export function SessionProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient()
  const [state, setState] = useState<{ open: boolean; reason?: string }>({ open: false })
  const waiter = useRef<((ok: boolean) => void) | null>(null)

  // Any 401 means our cached user is stale.
  useEffect(() => {
    const onUnauth = () => {
      qc.setQueryData(meKey, null)
      qc.setQueryData(staffMeKey, null)
    }
    window.addEventListener(UNAUTHENTICATED_EVENT, onUnauth)
    return () => window.removeEventListener(UNAUTHENTICATED_EVENT, onUnauth)
  }, [qc])

  const request = useCallback((reason?: string) => {
    waiter.current?.(false)
    setState({ open: true, reason })
    return new Promise<boolean>((resolve) => {
      waiter.current = resolve
    })
  }, [])

  const close = useCallback((signedIn: boolean) => {
    setState({ open: false })
    waiter.current?.(signedIn)
    waiter.current = null
  }, [])

  const value = useMemo(() => ({ ...state, request, close }), [state, request, close])
  return <PromptCtx.Provider value={value}>{children}</PromptCtx.Provider>
}

export function useSignInPrompt() {
  const v = useContext(PromptCtx)
  if (!v) throw new Error('useSignInPrompt outside SessionProvider')
  return v
}

export const tierName = (t: Me['tier']) => t[0].toUpperCase() + t.slice(1)
export type { Me, StaffMe }
