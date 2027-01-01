import { useSyncExternalStore } from 'react'

const screen = (query: string) => {
  const matching = window.matchMedia(query)
  const subscribe = (listener: () => void) => {
    matching.addEventListener('change', listener)
    return () => matching.removeEventListener('change', listener)
  }
  return () => useSyncExternalStore(subscribe, () => matching.matches)
}

// The same widths as the classes desktop: and wide: (global.css). Only for what classes can't do.

/** Anything bigger than a phone */
export const useIsDesktop = screen('(min-width: 46.5rem)')

/** A tablet, whose menu has only icons */
export const useIsTablet = screen('(min-width: 46.5rem) and (max-width: 74.99rem)')

/** Room for a second column beside the page's main one, as with the class beside: */
export const useHasRoomBeside = screen('(min-width: 62.5rem)')
