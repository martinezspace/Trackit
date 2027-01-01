import { useState } from 'react'
import { useLocation, useNavigate, type To } from 'react-router'
import { keep, keptAt, sayAfter, wayBackTo, wayOut, type Way } from './trail'

/**
 * Closes the window that's open at this address, by going back to the page it was opened from. Who came straight to the
 * window's address gets the page given here.
 */
export const useCloseWindow = (otherwise: To) => {
  const navigate = useNavigate()
  const go = (way: Way | undefined, to: To, said?: string) => {
    if (!way) return void navigate(to, { replace: true, preventScrollReset: true, state: said ? { confirmation: said } : undefined })
    if (said) sayAfter(way, said)
    void navigate(-way.steps)
  }
  return {
    close: () => go(wayOut(), otherwise),
    /** And says what was done */
    closeSaying: (said: string) => go(wayOut(), otherwise, said),
    /** To a page of its own, when the one under the window is gone */
    leaveFor: (page: string, said?: string) => go(wayBackTo(page), page, said),
  }
}

/** A number the page still has when the user comes back to it, such as how long its list was */
export const useKept = (name: string, atFirst: number) => {
  const { key } = useLocation()
  const [value, setValue] = useState(() => keptAt(key, name) ?? atFirst)
  const change = (next: number) => {
    setValue(next)
    keep(name, next)
  }
  return [value, change] as const
}
