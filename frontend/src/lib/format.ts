// Every price in the app is euros. Amounts come from the API; the UI only formats them.
const eurFmt = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' })
const eurRound = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 })

export const eur = (n: number) => eurFmt.format(n)
export const eurShort = (n: number) => (Number.isInteger(n) ? eurRound.format(n) : eurFmt.format(n))
export const signed = (n: number) => (n === 0 ? '—' : `${n < 0 ? '−' : '+'}${eurFmt.format(Math.abs(n))}`)

export const fmtDateTime = (iso: string) =>
  new Date(iso).toLocaleString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
export const fmtDay = (iso: string) => new Date(iso).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })
export const daysBetween = (from: string, to: string) => Math.max(1, Math.ceil((Date.parse(to) - Date.parse(from)) / 86_400_000))
