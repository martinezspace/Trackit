// Opening something from a long list and going back should land at the same place in it

/** What a link from a list carries to the page it opens, so that the page can link back. */
export type OpenedFrom = { list: 'transactions' | 'dashboard'; address: string }

/** What a link back to the list carries, so that the list finds its place again. */
export type BackToList = { restore: true }

type Place = { scrollY: number; shown: number }

const key = 'trackit.listPlace'

/** Called as the list is left. */
export const rememberPlace = (place: Place) => sessionStorage.setItem(key, JSON.stringify(place))

/** The place to go back to, once. */
export const takePlace = (): Place | undefined => {
  const stored = sessionStorage.getItem(key)
  sessionStorage.removeItem(key)
  if (!stored) return undefined
  const place: unknown = JSON.parse(stored)
  if (typeof place !== 'object' || place === null || !('scrollY' in place) || !('shown' in place)) return undefined
  const { scrollY, shown } = place
  return typeof scrollY === 'number' && typeof shown === 'number' ? { scrollY, shown } : undefined
}

export const openedFromOf = (state: unknown): OpenedFrom | undefined =>
  typeof state === 'object' && state !== null && 'openedFrom' in state
    ? (state.openedFrom as OpenedFrom)
    : undefined

export const isBackToList = (state: unknown): boolean =>
  typeof state === 'object' && state !== null && 'restore' in state && state.restore === true
