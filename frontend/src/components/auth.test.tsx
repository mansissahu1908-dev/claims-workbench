import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { api } from '../api'
import { AuthGate } from '../auth'

/** A tiny stand-in for the server's session. */
function server() {
  const state = { signedIn: false }
  const fetch = vi.fn(async (url: string, init: RequestInit) => {
    const reply = (status: number, body?: unknown) =>
      new Response(body === undefined ? null : JSON.stringify(body), { status })
    if (url.endsWith('/auth/login')) {
      const password = (init.body as URLSearchParams).get('password')
      if (password !== 'right') return reply(401, { detail: 'Wrong username or password.' })
      state.signedIn = true
      return reply(204)
    }
    return state.signedIn ? reply(200, { id: 1, name: 'Asha Tan' }) : reply(401, { detail: 'Sign in to continue.' })
  })
  vi.stubGlobal('fetch', fetch)
  return { state, fetch }
}

function show() {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <AuthGate><p>Private caseload</p></AuthGate>
    </QueryClientProvider>,
  )
}

async function signIn(password: string) {
  fireEvent.change(await screen.findByLabelText('Username'), { target: { value: 'asha' } })
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: password } })
  fireEvent.click(screen.getByRole('button', { name: 'Sign in' }))
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('AuthGate', () => {
  it('shows the app only after a correct sign in', async () => {
    server()
    show()

    await signIn('wrong')
    expect((await screen.findByRole('alert')).textContent).toContain('Wrong username or password')
    expect(screen.queryByText('Private caseload')).toBeNull()

    await signIn('right')
    expect(await screen.findByText('Private caseload')).toBeTruthy()
  })

  it('fetches a new CSRF token before signing in again', async () => {
    const { fetch } = server()
    show()

    await signIn('right')
    await screen.findByText('Private caseload')

    const urls = fetch.mock.calls.map(([url]) => url)
    const login = urls.findIndex((url) => url.endsWith('/auth/login'))
    expect(urls[login - 1]).toContain('/auth/me')
  })

  it('returns to sign in when the session expires', async () => {
    const { state } = server()
    state.signedIn = true
    show()
    await screen.findByText('Private caseload')

    state.signedIn = false
    await api('/claims').catch(() => {})

    await waitFor(() => expect(screen.queryByText('Private caseload')).toBeNull())
    expect(screen.getByRole('button', { name: 'Sign in' })).toBeTruthy()
  })

  it('echoes the CSRF cookie on writes', async () => {
    const { fetch } = server()
    document.cookie = 'XSRF-TOKEN=abc123'

    await api('/claims/1/status', { method: 'POST', body: {} }).catch(() => {})

    expect((fetch.mock.calls[0][1].headers as Record<string, string>)['X-XSRF-TOKEN']).toBe('abc123')
  })
})
