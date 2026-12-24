import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'

const Context = createContext<(message: string) => void>(() => {})
const VISIBLE_MS = 5000

/** One success message at a time, announced to screen readers. */
export function NotifyProvider({ children }: { children: ReactNode }) {
  const [notice, setNotice] = useState<{ id: number; message: string } | null>(null)
  const notify = useCallback((message: string) => setNotice((n) => ({ id: (n?.id ?? 0) + 1, message })), [])

  useEffect(() => {
    if (!notice) return
    const timer = setTimeout(() => setNotice(null), VISIBLE_MS)
    return () => clearTimeout(timer)
  }, [notice])

  return (
    <Context.Provider value={notify}>
      {children}
      <div className="toast-area" role="status" aria-live="polite">
        {notice && (
          <div className="toast" key={notice.id}>
            <span>{notice.message}</span>
            <button type="button" aria-label="Dismiss" onClick={() => setNotice(null)}>{'\u00d7'}</button>
          </div>
        )}
      </div>
    </Context.Provider>
  )
}

export const useNotify = () => useContext(Context)
