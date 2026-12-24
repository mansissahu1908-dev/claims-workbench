import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { DUPLICATE_HELP, isDuplicate, type ClaimDetail } from '../api'
import { money } from '../format'
import { useClaimAction } from '../useClaimAction'
import { Confirm } from './Confirm'
import { ErrorNote } from './Feedback'

/**
 * Remembers the version the adjuster was looking at when they started typing. Without this, a
 * background refetch would move the version forward and their write would silently overwrite
 * a change they never saw.
 */
function useEditBase(current: number) {
  const [base, setBase] = useState<number | null>(null)
  return {
    version: base ?? current,
    changedUnderneath: base !== null && base !== current,
    start: () => setBase((b) => b ?? current),
    reset: () => setBase(null),
  }
}

function ChangedWarning({ onReview }: { onReview: () => void }) {
  return (
    <div role="alert" className="warning">
      This claim changed while you were typing. Check the figures, then
      <button type="button" onClick={onReview}>confirm</button>
    </div>
  )
}

export function ReserveForm({ claim }: { claim: ClaimDetail }) {
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const edit = useEditBase(claim.version)
  const reserve = useClaimAction<{ amount: number; reason: string; expectedVersion: number }>(
    claim.id, 'reserve', 'PUT',
    (saved) => `Reserve on ${saved.claimNumber} set to ${money(saved.reserve, saved.currency)}`,
    () => { setAmount(''); setReason(''); edit.reset() })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    reserve.mutate({ amount: Number(amount), reason, expectedVersion: edit.version })
  }
  return (
    <form className="card" onSubmit={submit} onChange={edit.start}>
      <h2>Set reserve</h2>
      <label>
        New reserve ({claim.currency})
        <input type="number" min={claim.paid} step="0.01" required value={amount}
          onChange={(e) => setAmount(e.target.value)} />
      </label>
      <label>
        Reason
        <input required maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
      </label>
      {edit.changedUnderneath && <ChangedWarning onReview={edit.reset} />}
      <button disabled={reserve.isPending || edit.changedUnderneath}>Save reserve</button>
      <ErrorNote error={reserve.error} />
    </form>
  )
}

export function PaymentForm({ claim }: { claim: ClaimDetail }) {
  const [amount, setAmount] = useState('')
  const [reference, setReference] = useState('')
  // Stays the same across retries so the server applies the payment once.
  const [requestId, setRequestId] = useState(() => crypto.randomUUID())
  const edit = useEditBase(claim.version)
  const [confirming, setConfirming] = useState(false)
  const client = useQueryClient()
  const pay = useClaimAction<{ amount: number; reference: string; requestId: string; expectedVersion: number }>(
    claim.id, 'payments', 'POST',
    (saved, sent) => `Payment of ${money(sent.amount, saved.currency)} recorded on ${saved.claimNumber}`,
    () => {
      setAmount(''); setReference(''); setRequestId(crypto.randomUUID()); edit.reset()
    })

  if (claim.status !== 'APPROVED') {
    return <section className="card muted">Payments open once the claim is approved.</section>
  }
  const submit = (e: FormEvent) => {
    e.preventDefault()
    setConfirming(true)
  }
  const send = () => {
    setConfirming(false)
    pay.mutate({ amount: Number(amount), reference, requestId, expectedVersion: edit.version }, {
      onError: (error) => {
        if (!isDuplicate(error)) return
        // A new id lets a deliberate second payment through; the reload forces a review first.
        setRequestId(crypto.randomUUID())
        client.invalidateQueries({ queryKey: ['claim', claim.id] })
        client.invalidateQueries({ queryKey: ['events', claim.id] })
      },
    })
  }
  return (
    <form className="card" onSubmit={submit} onChange={() => { setConfirming(false); edit.start() }}>
      <h2>Record payment</h2>
      <label>
        Amount (up to {money(claim.outstanding, claim.currency)})
        <input type="number" min="0.01" max={claim.outstanding} step="0.01" required value={amount}
          onChange={(e) => setAmount(e.target.value)} />
      </label>
      <label>
        Reference
        <input required maxLength={100} value={reference} onChange={(e) => setReference(e.target.value)} />
      </label>
      {edit.changedUnderneath && <ChangedWarning onReview={edit.reset} />}
      {confirming ? (
        <Confirm question={`Pay ${money(Number(amount), claim.currency)} (${reference})? This cannot be undone here.`}
          disabled={edit.changedUnderneath} onConfirm={send} onCancel={() => setConfirming(false)} />
      ) : (
        <button disabled={pay.isPending || edit.changedUnderneath}>
          {pay.isPending ? 'Recording...' : 'Record payment'}
        </button>
      )}
      <ErrorNote error={isDuplicate(pay.error) ? new Error(DUPLICATE_HELP) : pay.error} />
    </form>
  )
}
