import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import type { ReactElement } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ClaimDetail } from '../api'
import { ReserveForm } from './Financials'
import { StatusActions } from './StatusActions'

const claim: ClaimDetail = {
  id: 7, claimNumber: 'CLM-0007', claimantName: 'Test', type: 'MOTOR', market: 'SG', status: 'UNDER_REVIEW',
  priority: 'LOW', currency: 'SGD', outstanding: 100, reportedAt: '', updatedAt: '', stale: false,
  version: 3, lossDate: '', description: '', reserve: 100, paid: 0, assignee: { id: 1, name: 'A' },
  claimant: { name: 'Test' }, policy: { policyNumber: 'P', type: 'MOTOR', startDate: '', endDate: '' },
  allowedTransitions: ['APPROVED', 'REJECTED'],
}

function setup(ui: ReactElement) {
  const client = new QueryClient()
  const wrap = (node: ReactElement) => <QueryClientProvider client={client}>{node}</QueryClientProvider>
  const view = render(wrap(ui))
  return { rerender: (node: ReactElement) => view.rerender(wrap(node)) }
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('StatusActions', () => {
  it('offers only the transitions the server allows', () => {
    setup(<StatusActions claim={claim} />)
    expect(screen.getAllByRole('button').map((b) => b.textContent)).toEqual(['Approved', 'Rejected'])
  })

  it('sends the loaded version and shows the server refusal', async () => {
    const fetch = vi.fn().mockResolvedValue(new Response(
      JSON.stringify({ detail: 'The claim was changed by someone else.', code: 'STALE_CLAIM' }),
      { status: 409 }))
    vi.stubGlobal('fetch', fetch)
    setup(<StatusActions claim={claim} />)

    fireEvent.click(screen.getByText('Approved'))

    await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('changed by someone else'))
    expect(JSON.parse(fetch.mock.calls[0][1].body).expectedVersion).toBe(3)
  })
})

describe('ReserveForm', () => {
  it('blocks saving when the claim changes while the adjuster is typing', () => {
    const view = setup(<ReserveForm claim={claim} />)
    fireEvent.change(screen.getByLabelText(/New reserve/), { target: { value: '250' } })

    view.rerender(<ReserveForm claim={{ ...claim, version: 4 }} />)

    expect(screen.getByRole('alert').textContent).toContain('changed while you were typing')
    expect((screen.getByText('Save reserve') as HTMLButtonElement).disabled).toBe(true)
  })
})
