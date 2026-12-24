import { createContext, useContext, useState, type ReactNode } from 'react'

const Context = createContext<{ adjusterId: number; setAdjusterId: (id: number) => void }>({
  adjusterId: 1,
  setAdjusterId: () => {},
})

/** Who is acting. A stand-in for authentication, not a security control. */
export function AdjusterProvider({ children }: { children: ReactNode }) {
  const [adjusterId, set] = useState(() => Number(localStorage.getItem('adjusterId')) || 1)
  const setAdjusterId = (id: number) => {
    localStorage.setItem('adjusterId', String(id))
    set(id)
  }
  return <Context.Provider value={{ adjusterId, setAdjusterId }}>{children}</Context.Provider>
}

export const useAdjuster = () => useContext(Context)
