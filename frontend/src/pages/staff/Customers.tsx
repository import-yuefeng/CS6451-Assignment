import { useInfiniteQuery, useMutation, useQueryClient, type InfiniteData } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Check, Search, TriangleAlert, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { ApiError } from '../../api/client'
import { getCustomers, liftBlock } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { Customer, CustomerCheck, CustomersResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Field, Notice, Sheet, Skeleton, Tag } from '../../components/ui'
import { spring } from '../../lib/motion'
import { useStaffMe } from '../../state/session'

const RESULT: Record<Customer['result'], { label: string; tone: 'green' | 'gold' | 'red' }> = {
  eligible: { label: 'Eligible', tone: 'green' },
  review: { label: 'Needs review', tone: 'gold' },
  blocked: { label: 'Blocked', tone: 'red' },
}
const TIER: Record<Customer['tier'], 'gold' | 'quiet' | 'blue'> = { gold: 'gold', silver: 'quiet', blue: 'blue' }

function CheckCell({ c }: { c: CustomerCheck }) {
  const [Icon, color] = c.status === 'pass' ? [Check, 'var(--accent)'] : c.status === 'warn' ? [TriangleAlert, 'var(--gold)'] : [X, 'var(--danger)']
  return (
    <span className="row gap-6" style={{ whiteSpace: 'nowrap', color: c.status === 'pass' ? 'var(--ink-2)' : color, fontWeight: c.status === 'pass' ? 400 : 600 }}>
      <Icon size={15} strokeWidth={2.25} color={color} />
      {c.label}
    </span>
  )
}

export default function CustomersPage() {
  const qc = useQueryClient()
  const toast = useToast()
  const [search, setSearch] = useState('')
  const [selectedId, setSelectedId] = useState<string | null>('c4')
  const [liftOpen, setLiftOpen] = useState(false)
  const [note, setNote] = useState('')
  const term = useDebounced(search.trim(), 300)
  const key = [...qk.customers, term] as const
  const q = useInfiniteQuery({
    queryKey: key,
    queryFn: ({ pageParam }) => getCustomers({ search: term, cursor: pageParam, limit: 25 }),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
  })
  const { isLoading, error } = q
  const all = q.data?.pages.flatMap((p) => p.customers) ?? []
  const total = q.data?.pages[0]?.total ?? 0
  const { data: staff } = useStaffMe()
  const isManager = staff?.role === 'manager'

  const lift = useMutation({
    mutationFn: () => liftBlock(selectedId!, note),
    onSuccess: (c) => {
      qc.setQueriesData<InfiniteData<CustomersResponse>>({ queryKey: qk.customers }, (d) => d && { ...d, pages: d.pages.map((p) => ({ ...p, customers: p.customers.map((x) => (x.id === c.id ? c : x)) })) })
      setLiftOpen(false)
      setNote('')
      toast(`Block lifted for ${c.name}`)
    },
  })

  const rows = all
  const sel = all.find((c) => c.id === selectedId)

  return (
    <div className="page stack gap-20" style={{ paddingTop: 12 }}>
      <div className="row between wrap gap-16" style={{ alignItems: 'flex-end' }}>
        <div>
          <h1 className="h1">Customers</h1>
          <p className="lede">Every booking runs these four checks on the server. Anything amber needs a person to look at it.</p>
        </div>
        <label className="field-box" style={{ width: 300, borderRadius: 999, height: 44 }}>
          <Search size={16} />
          <input type="search" placeholder="Name, email or license" aria-label="Search customers" value={search} onChange={(e) => setSearch(e.target.value)} />
        </label>
      </div>
      {error && <Notice tone="red">{(error as Error).message}</Notice>}
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) 380px', gap: 20, alignItems: 'start' }}>
        <div className="card-sm" style={{ overflow: 'hidden' }}>
          <table className="data">
            <thead><tr><th>Customer</th><th>Tier</th><th>License</th><th>Age</th><th>Rental history</th><th>Card</th><th>Result</th></tr></thead>
            <tbody>
              {isLoading && [1, 2, 3, 4, 5].map((i) => <tr key={i}><td colSpan={7}><Skeleton h={18} /></td></tr>)}
              <AnimatePresence initial={false}>
                {rows.map((c, i) => (
                  <motion.tr key={c.id} className="clickable" aria-selected={c.id === selectedId} onClick={() => setSelectedId(c.id)} tabIndex={0} onKeyDown={(e) => e.key === 'Enter' && setSelectedId(c.id)}
                    layout initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ ...spring, delay: i * 0.03 }}>
                    <td><strong>{c.name}</strong></td>
                    <td><Tag tone={TIER[c.tier]}>{c.tier[0].toUpperCase() + c.tier.slice(1)}</Tag></td>
                    <td><CheckCell c={c.checks.license} /></td>
                    <td><CheckCell c={c.checks.age} /></td>
                    <td><CheckCell c={c.checks.history} /></td>
                    <td><CheckCell c={c.checks.payment} /></td>
                    <td>
                      <AnimatePresence mode="popLayout" initial={false}>
                        <motion.span key={c.result} initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} exit={{ scale: 0.6, opacity: 0 }} transition={{ type: 'spring', bounce: 0.4, duration: 0.4 }} style={{ display: 'inline-block' }}>
                          <Tag tone={RESULT[c.result].tone}>{RESULT[c.result].label}</Tag>
                        </motion.span>
                      </AnimatePresence>
                    </td>
                  </motion.tr>
                ))}
              </AnimatePresence>
            </tbody>
          </table>
          {q.data && (
            <div className="row between" style={{ padding: '12px 14px', fontSize: 13 }}>
              <span className="muted">Showing {all.length} of {total}</span>
              {q.hasNextPage && <Button variant="secondary" size="sm" loading={q.isFetchingNextPage} onClick={() => q.fetchNextPage()}>Load more</Button>}
            </div>
          )}
        </div>

        <div className="sticky">
          <AnimatePresence mode="wait">
            {sel && (
              <motion.div key={sel.id} className="card" initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 24 }} transition={spring}>
                <div className="row between" style={{ alignItems: 'flex-start' }}>
                  <div>
                    <h2 className="h2" style={{ fontSize: 24 }}>{sel.name}</h2>
                    <div className="muted small" style={{ marginTop: 4 }}>Customer since {sel.since} · {sel.rentals} rentals</div>
                  </div>
                  <Tag tone={RESULT[sel.result].tone}>{RESULT[sel.result].label}</Tag>
                </div>
                {sel.blockReason && sel.result === 'blocked' && (
                  <div style={{ marginTop: 16 }}><Notice tone="red"><strong>Why:</strong> {sel.blockReason}</Notice></div>
                )}
                <div className="stack gap-4" style={{ marginTop: 18 }}>
                  {(Object.entries(sel.checks) as [string, CustomerCheck][]).map(([k, c]) => (
                    <div key={k} className="row between divider" style={{ padding: '10px 0', fontSize: 14 }}>
                      <span className="muted" style={{ textTransform: 'capitalize' }}>{k}</span>
                      <CheckCell c={c} />
                    </div>
                  ))}
                </div>
                {sel.audit.length > 0 && (
                  <>
                    <div className="cap" style={{ marginTop: 18 }}>Audit trail</div>
                    <ul style={{ listStyle: 'none', margin: '4px 0 0', padding: 0 }}>
                      <AnimatePresence initial={false}>
                        {sel.audit.map((a) => (
                          <motion.li key={a.at + a.text} className="divider" style={{ padding: '12px 0' }} initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} transition={spring}>
                            <div className="tab muted" style={{ fontSize: 12 }}>{a.at} · {a.by}</div>
                            <div style={{ fontSize: 14, marginTop: 2 }}>{a.text}</div>
                          </motion.li>
                        ))}
                      </AnimatePresence>
                    </ul>
                  </>
                )}
                {sel.result === 'blocked' && (
                  <>
                    <div className="row gap-10" style={{ marginTop: 18 }}>
                      <Button size="sm" onClick={() => toast(`Payment link sent to ${sel.name}`)}>Send payment link</Button>
                      <Button size="sm" variant="secondary" disabled={!isManager} title={isManager ? undefined : 'Only a manager can lift a block'} onClick={() => setLiftOpen(true)}>Lift block…</Button>
                    </div>
                    <div className="muted" style={{ marginTop: 10, fontSize: 12 }}>{isManager ? 'Lifting a block needs a note. It’s added to the audit trail.' : 'Only a manager can lift a block.'}</div>
                  </>
                )}
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </div>

      <Sheet open={liftOpen} onClose={() => setLiftOpen(false)} title="Lift the block"
        footer={<><Button variant="secondary" onClick={() => setLiftOpen(false)}>Cancel</Button><div className="grow"><Button full loading={lift.isPending} onClick={() => lift.mutate()}>Lift block</Button></div></>}>
        <p className="ink2" style={{ margin: 0, lineHeight: 1.5 }}>{sel?.name} will be able to book again. Their next booking goes to review first.</p>
        <Field label="Why are you lifting it?" value={note} onChange={(e) => setNote(e.target.value)} placeholder="e.g. Damage paid in full on Oct 5" error={lift.error instanceof ApiError ? lift.error.fields.note : undefined} autoFocus />
      </Sheet>
    </div>
  )
}

function useDebounced<T>(value: T, ms: number) {
  const [v, setV] = useState(value)
  useEffect(() => {
    const t = window.setTimeout(() => setV(value), ms)
    return () => window.clearTimeout(t)
  }, [value, ms])
  return v
}
