import { useSyncExternalStore } from 'react'

/** A yes or no that the user chose, kept in this browser. Every component using it changes together. */
export const storedFlag = (key: string, otherwise: boolean | (() => boolean)) => {
  const listeners = new Set<() => void>()
  const read = () => {
    const stored = localStorage.getItem(key)
    if (stored !== null) return stored === 'true'
    return typeof otherwise === 'function' ? otherwise() : otherwise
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
    /** Where there's no component */
    now: read,
  }
}
