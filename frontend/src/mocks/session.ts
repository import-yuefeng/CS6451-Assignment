// Mock sign-in session. A real backend would use an HttpOnly cookie; here the signed-in
// account id survives a page reload via sessionStorage (when there is one).
import type { LoyaltyTier } from '../api/types'
import { ACCOUNTS, type Account } from './data'

const KEY = 'roam.mock.session'
let current: string | null = (() => {
  try {
    return globalThis.sessionStorage?.getItem(KEY) ?? null
  } catch {
    return null
  }
})()

export function signIn(account: Account) {
  current = account.id
  try {
    globalThis.sessionStorage?.setItem(KEY, account.id)
  } catch {
    /* no storage */
  }
}

export function signOut() {
  current = null
  try {
    globalThis.sessionStorage?.removeItem(KEY)
  } catch {
    /* no storage */
  }
}

export const sessionAccount = (): Account | undefined => ACCOUNTS.find((a) => a.id === current)

/** Pricing tier for the current visitor: their loyalty tier, or Blue when signed out or staff. */
export const sessionTier = (): LoyaltyTier => sessionAccount()?.tier ?? 'blue'
