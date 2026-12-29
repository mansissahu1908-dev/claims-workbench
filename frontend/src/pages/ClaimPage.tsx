import { useQuery } from '@tanstack/react-query'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { api, ApiError, type ClaimDetail } from '../api'
import { Documents } from '../components/Documents'
import { ErrorNote, Loading } from '../components/Feedback'
import { PaymentForm, ReserveForm } from '../components/Financials'
import { Messages } from '../components/Messages'
import { StatusActions } from '../components/StatusActions'
import { Timeline } from '../components/Timeline'
import { label, money } from '../format'

const TABS = ['overview', 'financials', 'documents', 'messages', 'timeline']

export function ClaimPage() {
  const id = Number(useParams().id)
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') ?? 'overview'
  const query = useQuery({
    queryKey: ['claim', id],
    queryFn: () => api<ClaimDetail>(`/claims/${id}`),
    refetchInterval: 30_000,
  })

  if (query.isPending) return <Loading />
  const claim = query.data
  // "Not found" also means "not yours": never keep showing a cached copy of it.
  const gone = query.error instanceof ApiError && query.error.status === 404
  if (!claim || gone) {
    return (
      <>
        <Link to="/">← Caseload</Link>
        <ErrorNote error={query.error} onRetry={query.refetch} />
      </>
    )
  }

  return (
    <>
      <Link to="/">← Caseload</Link>
      <h1>{claim.claimNumber} <span className="badge">{label(claim.status)}</span></h1>
      <p className="muted">
        {claim.claimantName} · {label(claim.type)} · {claim.market} · {label(claim.priority)} priority ·
        Assigned to {claim.assignee.name}
      </p>
      {query.isError && <ErrorNote error={new Error('Showing the last loaded data. Refresh failed.')} onRetry={query.refetch} />}
      <div className="tiles">
        <div className="card"><span className="muted">Reserve</span><strong>{money(claim.reserve, claim.currency)}</strong></div>
        <div className="card"><span className="muted">Paid</span><strong>{money(claim.paid, claim.currency)}</strong></div>
        <div className="card"><span className="muted">Outstanding</span><strong>{money(claim.outstanding, claim.currency)}</strong></div>
      </div>

      <nav className="tabs">
        {TABS.map((t) => (
          <button key={t} aria-current={tab === t ? 'page' : undefined}
            onClick={() => setParams({ tab: t }, { replace: true })}>
            {label(t.toUpperCase())}
          </button>
        ))}
      </nav>

      {tab === 'overview' && (
        <>
          <section className="card">
            <h2>Loss</h2>
            <p>{claim.description}</p>
            <p className="muted">Loss date {claim.lossDate}</p>
            <h2>Claimant and policy</h2>
            <p>{claim.claimant.name} · {claim.claimant.email} · {claim.claimant.phone}</p>
            <p>{claim.policy.policyNumber}, cover {claim.policy.startDate} to {claim.policy.endDate}</p>
          </section>
          <StatusActions claim={claim} />
        </>
      )}
      {tab === 'financials' && (
        <div key={claim.id}>
          <ReserveForm claim={claim} />
          <PaymentForm claim={claim} />
        </div>
      )}
      {tab === 'documents' && <Documents claimId={claim.id} closed={claim.status === 'CLOSED'} />}
      {tab === 'messages' && <Messages claim={claim} />}
      {tab === 'timeline' && <Timeline claimId={claim.id} />}
    </>
  )
}
