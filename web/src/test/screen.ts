let phone = false

/** Shows the pages as on a phone, until the test ends. Without it they're as on a computer. */
export const showOnPhone = () => {
  phone = true
}

export const resetScreen = () => {
  phone = false
}

/** Stands in for window.matchMedia. Pages ask once and then listen, so what matches is read each time. */
export const matchMedia = (query: string) =>
  Object.defineProperty(new EventTarget(), 'matches', { get: () => query.includes('min-width') && !query.includes('max-width') && !phone }) as MediaQueryList
