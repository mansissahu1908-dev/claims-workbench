import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { api } from '../api'
import { ErrorNote } from '../components/Feedback'

export function LoginPage({ onSignedIn }: { onSignedIn: () => Promise<void> }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const login = useMutation({
    mutationFn: async () => {
      // Signing out discards the CSRF token; any request, even a 401, issues a new one.
      await api('/auth/me').catch(() => {})
      await api<void>('/auth/login', { method: 'POST', body: new URLSearchParams({ username, password }) })
    },
    onSuccess: onSignedIn,
  })
  const submit = (e: FormEvent) => { e.preventDefault(); login.mutate() }

  return (
    <form className="card login" onSubmit={submit}>
      <h1>ProtectYou Claims Workbench</h1>
      <label>
        Username
        <input autoComplete="username" required autoFocus value={username}
          onChange={(e) => setUsername(e.target.value)} />
      </label>
      <label>
        Password
        <input type="password" autoComplete="current-password" required value={password}
          onChange={(e) => setPassword(e.target.value)} />
      </label>
      <button className="primary" disabled={login.isPending}>Sign in</button>
      <ErrorNote error={login.error} />
    </form>
  )
}
