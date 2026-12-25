import { useQuery, useQueryClient } from '@tanstack/react-query'
import { createContext, useContext, useEffect, type ReactNode } from 'react'
import { api, ApiError, SESSION_EXPIRED, type Adjuster } from './api'
import { ErrorNote, Loading } from './components/Feedback'
import { LoginPage } from './pages/LoginPage'

const Context = createContext<{ user: Adjuster; signOut: () => Promise<void> }>({
  user: { id: 1, name: '' },
  signOut: async () => {},
})

export const useAuth = () => useContext(Context)

/** Renders the app only for a signed-in adjuster. The server enforces this; here it is for the user. */
export function AuthGate({ children }: { children: ReactNode }) {
  const client = useQueryClient()
  const me = useQuery({ queryKey: ['me'], queryFn: () => api<Adjuster>('/auth/me'), retry: false, staleTime: Infinity })

  // One adjuster's cached data must never be shown to the next.
  const forget = () => {
    client.setQueryData(['me'], null)
    client.removeQueries({ predicate: (query) => query.queryKey[0] !== 'me' })
  }

  useEffect(() => {
    window.addEventListener(SESSION_EXPIRED, forget)
    return () => window.removeEventListener(SESSION_EXPIRED, forget)
  })

  const signOut = async () => {
    await api<void>('/auth/logout', { method: 'POST' })
    forget()
  }

  if (me.isPending) return <Loading />
  if (me.data) return <Context.Provider value={{ user: me.data, signOut }}>{children}</Context.Provider>

  const signedOut = me.data === null || (me.error instanceof ApiError && me.error.status === 401)
  if (!signedOut) return <ErrorNote error={me.error} onRetry={me.refetch} />
  return <LoginPage onSignedIn={async () => { await me.refetch() }} />
}
