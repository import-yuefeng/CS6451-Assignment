// The mock server's clock. Real time by default; scripts/api-examples.ts pins it
// (globalThis.__MOCK_NOW__) so generated docs are the same on every run.
const pad = (n: number) => String(n).padStart(2, '0')

export function now(): Date {
  const pinned = (globalThis as { __MOCK_NOW__?: string }).__MOCK_NOW__
  return pinned ? new Date(pinned) : new Date()
}

/** Local date-time without zone, the format the API uses: 2026-10-16T09:30 */
export const localIso = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
export const today = () => localIso(now()).slice(0, 10)
export const addDays = (ymd: string, n: number) => {
  const d = new Date(`${ymd}T12:00`)
  d.setDate(d.getDate() + n)
  return localIso(d).slice(0, 10)
}
