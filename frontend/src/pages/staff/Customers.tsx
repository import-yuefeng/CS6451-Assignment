import { useInfiniteQuery, useMutation, useQueryClient, type InfiniteData } from '@tanstack/react-query'
import { AnimatePresence, motion } from 'motion/react'
import { Check, Search, TriangleAlert, X } from 'lucide-react'
import { useState } from 'react'
import { ApiError } from '../../api/client'
import { getCustomers, liftBlock } from '../../api/endpoints'
import { qk } from '../../api/hooks'
import type { Customer, CustomerCheck, CustomersResponse } from '../../api/types'
import { useToast } from '../../components/toast'
import { Button, Field, LiveTag, Notice, SearchBox, Sheet, Skeleton, Tag } from '../../components/ui'
import { useDebounced } from '../../lib/hooks'
import { rowDelay, spring, springFast } from '../../lib/motion'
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
    <span className="row gap-8" style={{ whiteSpace: 'nowrap', color: c.status === 'pass' ? 'var(--ink-2)' : color, fontWeight: c.status === 'pass' ? 400 : 600 }}>
      <Icon size={16} strokeWidth={2} color={color} />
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
    <div className="page stack gap-20">
      <div className="page-head">
        <div>
          <h1 className="h1">Customers</h1>
          <p className="lede">Every booking runs these four checks on the server. Anything amber needs a person to look at it.</p>
        </div>
        <SearchBox label="Search customers" placeholder="Name, email or license" icon={<Search size={16} />} value={search} onChange={setSearch} />
      </div>
      {error && <Notice tone="red">{(error as Error).message}</Notice>}
      <div className="split split-tight">
        <div className="card-sm card-flush">
          <div className="table-wrap">
            <table className="data">
              <thead><tr><th>Customer</th><th>Tier</th><th>License</th><th>Age</th><th>Rental history</th><th>Card</th><th>Result</th></tr></thead>
              <tbody>
                {isLoading && [1, 2, 3, 4, 5].map((i) => <tr key={i}><td colSpan={7}><Skeleton h={18} /></td></tr>)}
                <AnimatePresence initial={false}>
                  {rows.map((c, i) => (
                    <motion.tr key={c.id} className="clickable" aria-selected={c.id === selectedId} onClick={() => setSelectedId(c.id)} tabIndex={0} onKeyDown={(e) => e.key === 'Enter' && setSelectedId(c.id)}
                      layout initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ ...spring, delay: rowDelay(i) }}>
                      <td className="title">{c.name}</td>
                      <td><Tag tone={TIER[c.tier]}>{c.tier[0].toUpperCase() + c.tier.slice(1)}</Tag></td>
                      <td><CheckCell c={c.checks.license} /></td>
                      <td><CheckCell c={c.checks.age} /></td>
                      <td><CheckCell c={c.checks.history} /></td>
                      <td><CheckCell c={c.checks.payment} /></td>
                      <td><LiveTag id={c.result} tone={RESULT[c.result].tone}>{RESULT[c.result].label}</LiveTag></td>
                    </motion.tr>
                  ))}
                </AnimatePresence>
              </tbody>
            </table>
          </div>
          {q.data && (
            <div className="row between detail muted" style={{ padding: '12px 16px', minHeight: 64 }}>
              <span>Showing {all.length} of {total}</span>
              {q.hasNextPage && <Button variant="secondary" size="sm" loading={q.isFetchingNextPage} onClick={() => q.fetchNextPage()}>Load more</Button>}
            </div>
          )}
        </div>

        <div className="sticky">
          <AnimatePresence mode="wait">
            {sel && (
              <motion.div key={sel.id} className="card stack gap-16" initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 24, transition: springFast }} transition={spring}>
                <div className="row between top gap-12">
                  <div>
                    <h2 className="h2">{sel.name}</h2>
                    <div className="detail muted" style={{ marginTop: 4 }}>Customer since {sel.since} · {sel.rentals} rentals</div>
                  </div>
                  <Tag tone={RESULT[sel.result].tone}>{RESULT[sel.result].label}</Tag>
                </div>
                {sel.blockReason && sel.result === 'blocked' && <Notice tone="red"><strong>Why:</strong> {sel.blockReason}</Notice>}
                <ul className="list" style={{ fontSize: 14 }}>
                  {(Object.entries(sel.checks) as [string, CustomerCheck][]).map(([k, c]) => (
                    <li key={k} className="row between gap-12">
                      <span className="muted" style={{ textTransform: 'capitalize' }}>{k}</span>
                      <CheckCell c={c} />
                    </li>
                  ))}
                </ul>
                {sel.audit.length > 0 && (
                  <div className="stack gap-4">
                    <div className="cap">Audit trail</div>
                    <ul className="list">
                      <AnimatePresence initial={false}>
                        {sel.audit.map((a) => (
                          <motion.li key={a.at + a.text} initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} transition={spring}>
                            <div className="tab fine">{a.at} · {a.by}</div>
                            <div style={{ fontSize: 14, lineHeight: 1.45, marginTop: 4 }}>{a.text}</div>
                          </motion.li>
                        ))}
                      </AnimatePresence>
                    </ul>
                  </div>
                )}
                {sel.result === 'blocked' && (
                  <div className="stack gap-12">
                    <div className="row gap-12 wrap">
                      <Button size="sm" onClick={() => toast(`Payment link sent to ${sel.name}`)}>Send payment link</Button>
                      <Button size="sm" variant="secondary" disabled={!isManager} title={isManager ? undefined : 'Only a manager can lift a block'} onClick={() => setLiftOpen(true)}>Lift block…</Button>
                    </div>
                    <p className="fine">{isManager ? 'Lifting a block needs a note. It’s added to the audit trail.' : 'Only a manager can lift a block.'}</p>
                  </div>
                )}
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </div>

      <Sheet open={liftOpen} onClose={() => setLiftOpen(false)} title="Lift the block"
        footer={<><Button variant="secondary" onClick={() => setLiftOpen(false)}>Cancel</Button><div className="grow"><Button full loading={lift.isPending} onClick={() => lift.mutate()}>Lift block</Button></div></>}>
        <p className="body">{sel?.name} will be able to book again. Their next booking goes to review first.</p>
        <Field label="Why are you lifting it?" value={note} onChange={(e) => setNote(e.target.value)} placeholder="e.g. Damage paid in full on Oct 5" error={lift.error instanceof ApiError ? lift.error.fields.note : undefined} autoFocus />
      </Sheet>
    </div>
  )
}
