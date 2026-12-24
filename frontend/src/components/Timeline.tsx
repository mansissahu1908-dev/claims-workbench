import { useQuery } from '@tanstack/react-query'
import { api, type ClaimEvent } from '../api'
import { dateTime, label } from '../format'
import { ErrorNote, Loading } from './Feedback'

export function Timeline({ claimId }: { claimId: number }) {
  const events = useQuery({
    queryKey: ['events', claimId],
    queryFn: () => api<ClaimEvent[]>(`/claims/${claimId}/events`),
    refetchInterval: 30_000,
  })
  return (
    <section className="card">
      {events.isPending && <Loading />}
      <ErrorNote error={events.error} onRetry={events.refetch} />
      <ul>
        {events.data?.map((e) => (
          <li key={e.id}>
            <strong>{label(e.type)}</strong> <span className="muted">{e.actor}, {dateTime(e.occurredAt)}</span>
            <div>{e.detail}</div>
          </li>
        ))}
      </ul>
    </section>
  )
}
