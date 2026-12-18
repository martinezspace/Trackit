import { useSyncExternalStore } from 'react'

/** A yes or no that the user chose, kept in this browser. Every component using it changes together. */
export const storedFlag = (key: string, otherwise: boolean) => {
  const listeners = new Set<() => void>()
  const read = () => {
    const stored = localStorage.getItem(key)
    return stored === null ? otherwise : stored === 'true'
  }
  const subscribe = (listener: () => void) => {
    listeners.add(listener)
    return () => listeners.delete(listener)
  }
  return {
    set: (value: boolean) => {
      localStorage.setItem(key, String(value))
      listeners.forEach((listener) => listener())
    },
    use: () => useSyncExternalStore(subscribe, read),
  }
}
