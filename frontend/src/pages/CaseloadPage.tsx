import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { api, type Caseload, type ClaimSummary, type Page } from '../api'
import { useAdjuster } from '../adjuster'
import { ErrorNote, Loading } from '../components/Feedback'
import { dateTime, label, money } from '../format'

const STATUSES = ['NEW', 'UNDER_REVIEW', 'AWAITING_INFO', 'APPROVED', 'REJECTED', 'CLOSED']
const MARKETS = ['SG', 'HK', 'AU', 'MY', 'TH', 'ID']

export function CaseloadPage() {
  const { adjusterId } = useAdjuster()
  const [params, setParams] = useSearchParams()
  const everyone = params.get('scope') === 'all'
  const page = Number(params.get('page') ?? 0)

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key !== 'page') next.delete('page')
    setParams(next, { replace: true })
  }

  // Type freely; the URL (and so the request) follows after a short pause.
  const urlSearch = params.get('q') ?? ''
  const [search, setSearch] = useState(urlSearch)
  useEffect(() => setSearch(urlSearch), [urlSearch])
  useEffect(() => {
    if (search === urlSearch) return
    const timer = setTimeout(() => update('q', search), 300)
    return () => clearTimeout(timer)
  }, [search, params])

  const query = new URLSearchParams(params)
  query.delete('scope')
  if (!everyone) query.set('assigneeId', String(adjusterId))

  const claims = useQuery({
    queryKey: ['claims', 'list', query.toString()],
    queryFn: () => api<Page<ClaimSummary>>(`/claims?${query}`),
    placeholderData: keepPreviousData,
    refetchInterval: 30_000,
  })
  const summary = useQuery({
    queryKey: ['claims', 'summary', everyone ? 'all' : adjusterId],
    queryFn: () => api<Caseload>(`/claims/summary${everyone ? '' : `?assigneeId=${adjusterId}`}`),
    refetchInterval: 30_000,
  })

  const select = (key: string, title: string, options: string[]) => (
    <label>
      {title}
      <select value={params.get(key) ?? ''} onChange={(e) => update(key, e.target.value)}>
        <option value="">Any</option>
        {options.map((o) => <option key={o} value={o}>{o.length > 2 ? label(o) : o}</option>)}
      </select>
    </label>
  )

  return (
    <>
      <h1>{everyone ? 'All claims' : 'My caseload'}</h1>
      <ErrorNote error={summary.error} onRetry={summary.refetch} />
      {summary.data && (
        <div className="tiles">
          <div className="card"><span className="muted">Open claims</span><strong>{summary.data.openCount}</strong></div>
          <div className="card"><span className="muted">Untouched 7+ days</span><strong>{summary.data.staleCount}</strong></div>
          {summary.data.exposure.map((x) => (
            <div className="card" key={x.currency}>
              <span className="muted">Outstanding {x.currency}</span>
              <strong>{money(x.outstanding, x.currency)}</strong>
            </div>
          ))}
        </div>
      )}

      <div className="filters">
        <label>
          Search
          <input type="search" placeholder="Claim number or claimant" value={search}
            onChange={(e) => setSearch(e.target.value)} />
        </label>
        <label>
          Assigned to
          <select value={everyone ? 'all' : ''} onChange={(e) => update('scope', e.target.value)}>
            <option value="">Me</option>
            <option value="all">Everyone</option>
          </select>
        </label>
        {select('status', 'Status', STATUSES)}
        {select('market', 'Market', MARKETS)}
        {select('type', 'Type', ['MOTOR', 'PROPERTY'])}
        <label>
          Sort by
          <select value={params.get('sort') ?? 'updatedAt,desc'} onChange={(e) => update('sort', e.target.value)}>
            <option value="updatedAt,desc">Recently updated</option>
            <option value="updatedAt,asc">Longest untouched</option>
            <option value="priority,desc">Priority</option>
            <option value="outstanding,desc">Outstanding amount (not converted)</option>
            <option value="reportedAt,desc">Newest report</option>
          </select>
        </label>
      </div>

      {claims.isPending && <Loading />}
      <ErrorNote error={claims.error} onRetry={claims.refetch} />
      {claims.data && (
        <>
          <div className="scroll">
            <table className="stacked">
              <thead>
                <tr>
                  <th>Claim</th><th>Claimant</th><th>Type</th><th>Market</th><th>Status</th>
                  <th>Priority</th><th className="num">Outstanding</th><th>Last activity</th>
                </tr>
              </thead>
              <tbody>
                {claims.data.items.map((c) => (
                  <tr key={c.id}>
                    <td data-label="Claim"><Link to={`/claims/${c.id}`}>{c.claimNumber}</Link></td>
                    <td data-label="Claimant">{c.claimantName}</td>
                    <td data-label="Type">{label(c.type)}</td>
                    <td data-label="Market">{c.market}</td>
                    <td data-label="Status"><span className="badge">{label(c.status)}</span></td>
                    <td data-label="Priority" className={c.priority === 'HIGH' ? 'high' : ''}>{label(c.priority)}</td>
                    <td data-label="Outstanding" className="num">{money(c.outstanding, c.currency)}</td>
                    <td data-label="Last activity">
                      <span>{dateTime(c.updatedAt)} {c.stale && <span className="badge failed">Stale</span>}</span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {claims.data.items.length === 0 && <p className="muted">No claims match these filters.</p>}
          <div className="row">
            <button disabled={page === 0} onClick={() => update('page', String(page - 1))}>Previous</button>
            <span className="muted">{claims.data.totalItems} claims</span>
            <button disabled={page + 1 >= claims.data.totalPages} onClick={() => update('page', String(page + 1))}>
              Next
            </button>
          </div>
        </>
      )}
    </>
  )
}
