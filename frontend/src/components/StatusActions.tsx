import { useState } from 'react'
import type { ClaimDetail, Status } from '../api'
import { label } from '../format'
import { useClaimAction } from '../useClaimAction'
import { ErrorNote } from './Feedback'

/** Offers only the moves the server says are legal. The server still enforces them. */
export function StatusActions({ claim }: { claim: ClaimDetail }) {
  const [reason, setReason] = useState('')
  const change = useClaimAction<{ toStatus: Status; reason: string; expectedVersion: number }>(
    claim.id, 'status', 'POST', () => setReason(''))

  return (
    <section className="card">
      <h2>Move claim</h2>
      <label>
        Reason
        <input value={reason} maxLength={500} onChange={(e) => setReason(e.target.value)}
          placeholder="Required to reject, request information or send back" />
      </label>
      <div className="row">
        {claim.allowedTransitions.map((to) => (
          <button key={to} disabled={change.isPending}
            onClick={() => change.mutate({ toStatus: to, reason, expectedVersion: claim.version })}>
            {label(to)}
          </button>
        ))}
      </div>
      <ErrorNote error={change.error} />
    </section>
  )
}
