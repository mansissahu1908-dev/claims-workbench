import { useState } from 'react'
import type { ClaimDetail, Status } from '../api'
import { label } from '../format'
import { useClaimAction } from '../useClaimAction'
import { Confirm } from './Confirm'
import { ErrorNote } from './Feedback'

/** Offers only the moves the server says are legal. The server still enforces them. */
export function StatusActions({ claim }: { claim: ClaimDetail }) {
  const [reason, setReason] = useState('')
  const change = useClaimAction<{ toStatus: Status; reason: string; expectedVersion: number }>(
    claim.id, 'status', 'POST',
    (saved) => `Claim ${saved.claimNumber} moved to ${label(saved.status)}`,
    () => setReason(''))
  // Ends the claim's exposure, so ask first.
  const [confirming, setConfirming] = useState<Status | null>(null)
  const move = (toStatus: Status) => {
    setConfirming(null)
    change.mutate({ toStatus, reason, expectedVersion: claim.version })
  }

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
            onClick={() => (to === 'REJECTED' || to === 'CLOSED' ? setConfirming(to) : move(to))}>
            {label(to)}
          </button>
        ))}
      </div>
      {confirming && (
        <Confirm question={`Move ${claim.claimNumber} to ${label(confirming)}?`}
          onConfirm={() => move(confirming)} onCancel={() => setConfirming(null)} />
      )}
      <ErrorNote error={change.error} />
    </section>
  )
}
