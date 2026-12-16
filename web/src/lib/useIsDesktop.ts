import { useSyncExternalStore } from 'react'

// The same width as the desktop: classes (--breakpoint-desktop in global.css)
const wide = window.matchMedia('(min-width: 51.3125rem)')

const subscribe = (listener: () => void) => {
  wide.addEventListener('change', listener)
  return () => wide.removeEventListener('change', listener)
}

/** Only for what classes can't do. Use `desktop:` whenever possible. */
export const useIsDesktop = () => useSyncExternalStore(subscribe, () => wide.matches)
