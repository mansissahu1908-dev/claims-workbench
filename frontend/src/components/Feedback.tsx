import { ApiError } from '../api'

export function ErrorNote({ error, onRetry }: { error: Error | null; onRetry?: () => void }) {
  if (!error) return null
  const fields = error instanceof ApiError ? Object.entries(error.fields) : []
  return (
    <div role="alert" className="error">
      {error.message}
      {fields.map(([field, message]) => (
        <div key={field}>{field}: {message}</div>
      ))}
      {onRetry && <button type="button" onClick={onRetry}>Retry</button>}
    </div>
  )
}

export function Loading() {
  return <p className="muted" role="status">Loading…</p>
}
