// Mirrors docs/api-contract.md.
export type Status = 'NEW' | 'UNDER_REVIEW' | 'AWAITING_INFO' | 'APPROVED' | 'REJECTED' | 'CLOSED'

export interface Adjuster { id: number; name: string }

export interface ClaimSummary {
  id: number; claimNumber: string; claimantName: string; type: 'MOTOR' | 'PROPERTY'; market: string
  status: Status; priority: 'LOW' | 'MEDIUM' | 'HIGH'; currency: string; outstanding: number
  reportedAt: string; updatedAt: string; stale: boolean
}

export interface ClaimDetail extends ClaimSummary {
  version: number; lossDate: string; description: string; reserve: number; paid: number
  assignee: Adjuster
  claimant: { name: string; email?: string; phone?: string }
  policy: { policyNumber: string; type: string; startDate: string; endDate: string }
  allowedTransitions: Status[]
}

export interface Page<T> { items: T[]; page: number; size: number; totalItems: number; totalPages: number }
export interface Caseload {
  openCount: number; staleCount: number
  exposure: { currency: string; outstanding: number; claimCount: number }[]
}
export interface ClaimEvent { id: number; type: string; detail: string; actor: string; occurredAt: string }
export interface Doc { id: number; filename: string; contentType: string; sizeBytes: number; uploadedAt: string }
export interface Repairer { id: number; name: string; market: string }
export interface Message {
  id: number; repairerName: string; body: string; status: 'PENDING' | 'SENT' | 'FAILED'
  attempts: number; createdAt: string; sentAt?: string
}

/** The server has already seen this requestId with different content. */
export const isDuplicate = (error: unknown) => error instanceof ApiError && error.code === 'DUPLICATE_REQUEST'

export const DUPLICATE_HELP =
  'An earlier attempt from this form already reached the server. Check the timeline before sending again.'

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code: string,
    readonly fields: Record<string, string> = {},
  ) {
    super(message)
  }
}

const TIMEOUT_MS = 10_000
const UPLOAD_TIMEOUT_MS = 120_000

/** Fired when the server no longer recognises the session. */
export const SESSION_EXPIRED = 'session-expired'

/** Spring Security expects the token from its cookie to be echoed in a header on writes. */
const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1]

export async function api<T>(
  path: string,
  options: { method?: string; body?: unknown } = {},
): Promise<T> {
  const { method = 'GET', body } = options
  const headers: Record<string, string> = {}
  const token = csrfToken()
  if (method !== 'GET' && token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token)
  const isUpload = body instanceof FormData
  // The browser sets the content type itself for form data.
  const isForm = isUpload || body instanceof URLSearchParams
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'

  let response: Response
  try {
    response = await fetch(`/api/v1${path}`, {
      method,
      headers,
      body: isForm ? body : body === undefined ? undefined : JSON.stringify(body),
      signal: AbortSignal.timeout(isUpload ? UPLOAD_TIMEOUT_MS : TIMEOUT_MS),
    })
  } catch {
    throw new ApiError(
      method === 'GET'
        ? 'The server did not respond.'
        : 'No response from the server. Check the timeline before trying again.',
      0,
      'NETWORK',
    )
  }
  if (response.status === 401 && !path.startsWith('/auth/')) window.dispatchEvent(new Event(SESSION_EXPIRED))
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    throw new ApiError(
      problem.detail ?? `Request failed (${response.status})`,
      response.status,
      problem.code ?? 'UNKNOWN',
      problem.errors,
    )
  }
  return (response.status === 204 ? undefined : response.json()) as Promise<T>
}
