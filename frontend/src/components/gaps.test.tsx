import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ClaimDetail } from '../api'
import { PaymentForm, ReserveForm } from './Financials'
import { StatusActions } from './StatusActions'

const claim = {
  id: 3, claimNumber: 'CLM-0003', status: 'APPROVED', version: 1, currency: 'MYR',
  reserve: 8500, paid: 2000, outstanding: 6500, allowedTransitions: ['CLOSED', 'UNDER_REVIEW'],
} as ClaimDetail

const wrap = (children: ReactNode) => <QueryClientProvider client={new QueryClient()}>{children}</QueryClientProvider>

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  sessionStorage.clear()
})

/** Every response is lost, so nothing is ever confirmed. */
function lostResponses() {
  const fetch = vi.fn(async (_url: string, _init: RequestInit) => { throw new TypeError('connection lost') })
  vi.stubGlobal('fetch', fetch)
  return () => fetch.mock.calls.map(([, init]) => JSON.parse(init.body as string).requestId as string)
}

async function pay(amount: string) {
  fireEvent.change(screen.getByLabelText(/Amount/), { target: { value: amount } })
  fireEvent.change(screen.getByLabelText('Reference'), { target: { value: 'INV-1' } })
  fireEvent.click(screen.getByRole('button', { name: 'Record payment' }))
  fireEvent.click(screen.getByRole('button', { name: 'Confirm' }))
  await screen.findByRole('alert')
}

describe('unconfirmed payments', () => {
  it('reuses the requestId after the form is left and reopened', async () => {
    const sent = lostResponses()

    render(wrap(<PaymentForm claim={claim} />))
    await pay('100')
    cleanup()
    render(wrap(<PaymentForm claim={claim} />))
    await pay('100')
    cleanup()
    render(wrap(<PaymentForm claim={claim} />))
    await pay('200')

    await waitFor(() => expect(sent()).toHaveLength(3))
    const [first, again, different] = sent()
    expect(again).toBe(first)
    expect(different).not.toBe(first)
  })
})

describe('status changes', () => {
  it('are blocked when the claim changed after editing began', () => {
    const { rerender } = render(wrap(<StatusActions claim={claim} />))
    fireEvent.change(screen.getByLabelText('Reason'), { target: { value: 'Needs another look' } })

    rerender(wrap(<StatusActions claim={{ ...claim, version: 2 }} />))

    const move = screen.getByRole('button', { name: /under review/i }) as HTMLButtonElement
    expect(move.disabled).toBe(true)
    fireEvent.click(screen.getByRole('button', { name: 'confirm' }))
    expect(move.disabled).toBe(false)
  })

  it('cannot be confirmed once the claim changes under the question', () => {
    const { rerender } = render(wrap(<StatusActions claim={claim} />))
    fireEvent.click(screen.getByRole('button', { name: /closed/i }))

    rerender(wrap(<StatusActions claim={{ ...claim, version: 2 }} />))

    expect((screen.getByRole('button', { name: 'Confirm' }) as HTMLButtonElement).disabled).toBe(true)
  })
})

describe('reserve form', () => {
  it.each(['CLOSED', 'REJECTED'] as const)('is not offered on a %s claim', (status) => {
    render(wrap(<ReserveForm claim={{ ...claim, status }} />))

    expect(screen.queryByRole('button', { name: 'Save reserve' })).toBeNull()
    expect(screen.getByText(/reserve cannot change/)).toBeTruthy()
  })
})
