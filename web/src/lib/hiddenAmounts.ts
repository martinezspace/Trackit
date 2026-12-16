import { useSyncExternalStore } from 'react'

const listeners = new Set<() => void>()

const areHidden = () => localStorage.getItem('hideAmounts') === 'true'

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** For using the app around other people. Percentages stay visible. */
export const setAmountsHidden = (hidden: boolean) => {
  localStorage.setItem('hideAmounts', String(hidden))
  listeners.forEach((listener) => listener())
}

export const useAmountsHidden = () => useSyncExternalStore(subscribe, areHidden)
