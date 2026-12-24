import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import type { ReactElement } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ClaimDetail, Message } from '../api'
import { NotifyProvider } from '../notify'
import { CaseloadPage } from '../pages/CaseloadPage'
import { Documents } from './Documents'
import { Messages } from './Messages'

const claim = { id: 5, market: 'SG', status: 'UNDER_REVIEW' } as ClaimDetail
const failed: Message = {
  id: 9, repairerName: 'Offline Motors', body: 'Quote please', status: 'FAILED', attempts: 3, createdAt: '2026-01-01T00:00:00Z',
}

type Route = (url: string, init: RequestInit) => [body: unknown, status?: number]

/** Replaces the server; returns the mock so tests can inspect what was sent. */
function server(route: Route) {
  const fetch = vi.fn(async (url: string, init: RequestInit) => {
    const [body, status = 200] = route(url, init)
    return new Response(JSON.stringify(body), { status })
  })
  vi.stubGlobal('fetch', fetch)
  const sent = (method: string) => fetch.mock.calls.filter(([, init]) => init.method === method)
  return { fetch, sent }
}

function show(ui: ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <NotifyProvider><MemoryRouter>{ui}</MemoryRouter></NotifyProvider>
    </QueryClientProvider>,
  )
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('Messages', () => {
  const routes = (post: ReturnType<Route>): Route => (url, init) => {
    if (init.method === 'POST') return post
    if (url.includes('/repairers')) return [[{ id: 1, name: 'Lion City Auto', market: 'SG' }]]
    return [[failed]]
  }

  async function write() {
    await screen.findByRole('option', { name: 'Lion City Auto' })
    fireEvent.change(screen.getByLabelText(/Repairer in SG/), { target: { value: '1' } })
    fireEvent.change(screen.getByLabelText('Message'), { target: { value: 'Please quote' } })
    fireEvent.click(screen.getByRole('button', { name: 'Send' }))
  }

  it('confirms that a message was queued and clears the box', async () => {
    server(routes([{ ...failed, repairerName: 'Lion City Auto', status: 'PENDING' }, 202]))
    show(<Messages claim={claim} />)

    await write()

    await waitFor(() => expect(screen.getByRole('status').textContent).toContain('Message to Lion City Auto queued'))
    expect((screen.getByLabelText('Message') as HTMLTextAreaElement).value).toBe('')
  })

  it('keeps the text and uses a new requestId after a duplicate', async () => {
    const api = server(routes([{ code: 'DUPLICATE_REQUEST' }, 409]))
    show(<Messages claim={claim} />)

    await write()
    await screen.findByText(/already reached the server/)
    fireEvent.click(screen.getByRole('button', { name: 'Send' }))

    await waitFor(() => expect(api.sent('POST')).toHaveLength(2))
    const [first, second] = api.sent('POST').map(([, init]) => JSON.parse(init.body as string).requestId)
    expect(first).not.toBe(second)
    expect((screen.getByLabelText('Message') as HTMLTextAreaElement).value).toBe('Please quote')
  })

  it('retries a failed message', async () => {
    const api = server(routes([{ ...failed, status: 'PENDING' }, 202]))
    show(<Messages claim={claim} />)

    fireEvent.click(await screen.findByRole('button', { name: 'Retry' }))

    await waitFor(() => expect(api.sent('POST')[0][0]).toContain('/messages/9/retry'))
  })

  it('offers no new message on a closed claim', () => {
    server(routes([{}]))
    show(<Messages claim={{ ...claim, status: 'CLOSED' }} />)

    expect(screen.queryByRole('button', { name: 'Send' })).toBeNull()
  })
})

describe('Documents', () => {
  const pdf = new File(['%PDF-1.4'], 'estimate.pdf', { type: 'application/pdf' })
  const choose = () => fireEvent.change(screen.getByLabelText(/Attach/), { target: { files: [pdf] } })

  it('retries a failed upload with the same requestId', async () => {
    let attempts = 0
    const api = server((_url, init) => {
      if (init.method !== 'POST') return [[]]
      attempts++
      return attempts === 1 ? [{ detail: 'Something went wrong' }, 500] : [{ filename: 'estimate.pdf' }, 201]
    })
    show(<Documents claimId={5} closed={false} />)

    choose()
    fireEvent.click(await screen.findByRole('button', { name: 'Retry' }))

    await waitFor(() => expect(screen.getByRole('status').textContent).toContain('estimate.pdf uploaded'))
    const ids = api.sent('POST').map(([, init]) => (init.body as FormData).get('requestId'))
    expect(ids).toHaveLength(2)
    expect(ids[0]).toBe(ids[1])
  })

  it('lists documents but offers no upload on a closed claim', async () => {
    server(() => [[{ id: 1, filename: 'old.pdf', sizeBytes: 100, uploadedAt: '2026-01-01T00:00:00Z' }]])
    show(<Documents claimId={5} closed />)

    expect(await screen.findByRole('link', { name: 'old.pdf' })).toBeTruthy()
    expect(screen.queryByLabelText(/Attach/)).toBeNull()
  })
})

describe('CaseloadPage', () => {
  const row = {
    id: 2, claimNumber: 'CLM-0002', claimantName: 'Emily Chan', type: 'PROPERTY', market: 'HK', status: 'UNDER_REVIEW',
    priority: 'HIGH', currency: 'HKD', outstanding: 42000, updatedAt: '2026-01-01T00:00:00Z', stale: true,
  }
  const routes: Route = (url) =>
    url.includes('/claims/summary')
      ? [{ openCount: 1, staleCount: 1, exposure: [{ currency: 'HKD', outstanding: 42000, claimCount: 1 }] }]
      : [{ items: [row], page: 0, size: 20, totalItems: 1, totalPages: 1 }]

  it('shows exposure and flags stale claims', async () => {
    server(routes)
    show(<CaseloadPage />)

    expect(await screen.findByRole('link', { name: 'CLM-0002' })).toBeTruthy()
    expect(screen.getByText('Stale')).toBeTruthy()
    expect((await screen.findByText('Outstanding HKD')).parentElement?.textContent).toContain('42,000.00')
  })

  it('searches once after typing stops, not on every keystroke', async () => {
    const api = server(routes)
    show(<CaseloadPage />)
    await screen.findByRole('link', { name: 'CLM-0002' })

    for (const q of ['e', 'em', 'emi']) {
      fireEvent.change(screen.getByLabelText('Search'), { target: { value: q } })
    }

    const searches = () => api.fetch.mock.calls.map(([url]) => url).filter((url) => url.includes('q='))
    await waitFor(() => expect(searches()).toHaveLength(1))
    expect(searches()[0]).toContain('q=emi')
  })
})
