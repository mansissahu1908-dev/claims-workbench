import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom'
import { AdjusterProvider, useAdjuster } from './adjuster'
import { api, ApiError, type Adjuster } from './api'
import { NotifyProvider } from './notify'
import { CaseloadPage } from './pages/CaseloadPage'
import { ClaimPage } from './pages/ClaimPage'
import './styles.css'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Retry one network or server failure; a 4xx will not fix itself. Writes are never retried.
      retry: (count, error) => count < 1 && !(error instanceof ApiError && error.status >= 400 && error.status < 500),
    },
  },
})

function Header() {
  const { adjusterId, setAdjusterId } = useAdjuster()
  const adjusters = useQuery({ queryKey: ['adjusters'], queryFn: () => api<Adjuster[]>('/adjusters') })
  return (
    <header>
      <Link to="/"><strong>ProtectYou</strong> Claims Workbench</Link>
      <label>
        Acting as
        <select value={adjusterId} onChange={(e) => setAdjusterId(Number(e.target.value))}>
          {adjusters.data?.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
        </select>
      </label>
    </header>
  )
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <NotifyProvider>
      <AdjusterProvider>
        <BrowserRouter>
          <Header />
          <main>
            <Routes>
              <Route path="/" element={<CaseloadPage />} />
              <Route path="/claims/:id" element={<ClaimPage />} />
              <Route path="*" element={<p>Page not found. <Link to="/">Go to the caseload</Link></p>} />
            </Routes>
          </main>
        </BrowserRouter>
      </AdjusterProvider>
      </NotifyProvider>
    </QueryClientProvider>
  </StrictMode>,
)
