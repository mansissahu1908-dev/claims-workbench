import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { api, DUPLICATE_HELP, isDuplicate, type ClaimDetail, type Message, type Repairer } from '../api'
import { useAdjuster } from '../adjuster'
import { dateTime, label } from '../format'
import { useNotify } from '../notify'
import { ErrorNote, Loading } from './Feedback'

export function Messages({ claim }: { claim: ClaimDetail }) {
  const client = useQueryClient()
  const { adjusterId } = useAdjuster()
  const notify = useNotify()
  const [repairerId, setRepairerId] = useState('')
  const [body, setBody] = useState('')
  const [requestId, setRequestId] = useState(() => crypto.randomUUID())

  const repairers = useQuery({
    queryKey: ['repairers', claim.market],
    queryFn: () => api<Repairer[]>(`/repairers?market=${claim.market}`),
  })
  const messages = useQuery({
    queryKey: ['messages', claim.id],
    queryFn: () => api<Message[]>(`/claims/${claim.id}/messages`),
    refetchInterval: (query) => (query.state.data?.some((m) => m.status === 'PENDING') ? 3000 : 30_000),
  })
  const refresh = () => {
    client.invalidateQueries({ queryKey: ['messages', claim.id] })
    client.invalidateQueries({ queryKey: ['events', claim.id] })
  }
  const send = useMutation({
    mutationFn: () => api<Message>(`/claims/${claim.id}/messages`, {
      method: 'POST', adjusterId, body: { repairerId: Number(repairerId), body, requestId },
    }),
    onSuccess: (message) => {
      notify(`Message to ${message.repairerName} queued`)
      setBody(''); setRequestId(crypto.randomUUID()); refresh()
    },
    onError: (error) => {
      if (isDuplicate(error)) { setRequestId(crypto.randomUUID()); refresh() }
    },
  })
  const retry = useMutation({
    mutationFn: (id: number) => api<Message>(`/messages/${id}/retry`, { method: 'POST', adjusterId }),
    onSuccess: (message) => {
      notify(`Message to ${message.repairerName} queued again`)
      refresh()
    },
  })

  const submit = (e: FormEvent) => { e.preventDefault(); send.mutate() }

  return (
    <>
      {claim.status !== 'CLOSED' && (
        <form className="card" onSubmit={submit}>
          <label>
            Repairer in {claim.market}
            <select required value={repairerId} onChange={(e) => setRepairerId(e.target.value)}>
              <option value="">Choose…</option>
              {repairers.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
            </select>
          </label>
          <label>
            Message
            <textarea required maxLength={2000} rows={3} value={body} onChange={(e) => setBody(e.target.value)} />
          </label>
          <button disabled={send.isPending}>Send</button>
          <ErrorNote error={isDuplicate(send.error) ? new Error(DUPLICATE_HELP) : send.error ?? repairers.error} />
        </form>
      )}
      <section className="card">
        {messages.isPending && <Loading />}
        <ErrorNote error={messages.error ?? retry.error} onRetry={messages.refetch} />
        {messages.data?.length === 0 && <p className="muted">No messages yet.</p>}
        <ul>
          {messages.data?.map((m) => (
            <li key={m.id}>
              <span className={`badge ${m.status.toLowerCase()}`}>{label(m.status)}</span>{' '}
              <strong>{m.repairerName}</strong> <span className="muted">{dateTime(m.createdAt)}</span>
              <p>{m.body}</p>
              {m.status === 'FAILED' && (
                <button disabled={retry.isPending} onClick={() => retry.mutate(m.id)}>Retry</button>
              )}
            </li>
          ))}
        </ul>
      </section>
    </>
  )
}
