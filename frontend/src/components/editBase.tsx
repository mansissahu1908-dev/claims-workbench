import { useState } from 'react'

/**
 * Remembers the version the adjuster was looking at when they started editing. Without this, a
 * background refetch would move the version forward and their write would silently overwrite
 * a change they never saw.
 */
export function useEditBase(current: number) {
  const [base, setBase] = useState<number | null>(null)
  return {
    version: base ?? current,
    changedUnderneath: base !== null && base !== current,
    start: () => setBase((b) => b ?? current),
    reset: () => setBase(null),
  }
}

export function ChangedWarning({ onReview }: { onReview: () => void }) {
  return (
    <div role="alert" className="warning">
      This claim changed while you were editing. Check it, then
      <button type="button" onClick={onReview}>confirm</button>
    </div>
  )
}
