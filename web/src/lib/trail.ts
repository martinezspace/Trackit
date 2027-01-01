import { useSyncExternalStore } from 'react'

// The pages the user went through in this tab, so that going back leads to where they came from, and closing a window
// doesn't leave it in the history for the back button to open again.

type Stop = {
  /** The router's name for this place in the history */
  key: string
  /** The page's own address, which windows over it have in theirs */
  page: string
  /** With what was chosen on it */
  address: string
  isWindow: boolean
  title?: string
  scrollY: number
  /** What the page remembers about itself, such as how long its list is */
  kept: Record<string, number>
  /** Said on the page once the user is back on it, such as that something was deleted */
  said?: string
}

type Trail = { stops: Stop[]; at: number }

const storageKey = 'trackit.trail'
// Nobody goes back further, and it's saved on every step
const longest = 50

const stored = (): Trail => {
  try {
    const trail = JSON.parse(sessionStorage.getItem(storageKey) ?? 'null') as Trail | null
    if (trail?.stops[trail.at]) return trail
  } catch {
    // Written by another version of the app
  }
  return { stops: [], at: -1 }
}

let trail = stored()
const listeners = new Set<() => void>()

const change = (next: Trail) => {
  const extra = Math.max(0, next.stops.length - longest)
  trail = { stops: next.stops.slice(extra), at: next.at - extra }
  sessionStorage.setItem(storageKey, JSON.stringify(trail))
  listeners.forEach((listener) => listener())
}

const changeStop = (index: number, changes: Partial<Stop>) =>
  change({ ...trail, stops: trail.stops.map((stop, each) => (each === index ? { ...stop, ...changes } : stop)) })

/** For when someone logs out, because names of their accounts are in it */
export const forgetTrail = () => change({ stops: [], at: -1 })

export const stopNow = (): Stop | undefined => trail.stops[trail.at]

type Arrival = Pick<Stop, 'key' | 'page' | 'address' | 'isWindow'>

/** Called for each address the user comes to, in whichever way. */
export const arrive = (arrival: Arrival, action: 'PUSH' | 'REPLACE' | 'POP') => {
  const { stops, at } = trail
  const from = stopNow()
  const isSamePage = from?.page === arrival.page
  const fresh: Stop = { ...arrival, title: isSamePage ? from.title : undefined, scrollY: isSamePage ? from.scrollY : 0, kept: {} }
  // The first page of every visit has the same key, so the address has to fit too
  const known = stops.findIndex(({ key, address }) => key === arrival.key && address === arrival.address)

  if (known >= 0) {
    change({
      stops: stops.map((stop, index) =>
        index === known ? { ...stop, ...arrival } : index === at && stop.said ? { ...stop, said: undefined } : stop,
      ),
      at: known,
    })
  } else if (action === 'PUSH') {
    const before = stops.slice(0, at + 1).map((stop) => (stop.said ? { ...stop, said: undefined } : stop))
    change({ stops: [...before, fresh], at: before.length })
  } else if (action === 'REPLACE' && from) {
    change({ stops: stops.with(at, { ...fresh, kept: isSamePage ? from.kept : {} }), at })
  } else {
    // Back to before the trail began, so nothing is known about what's around
    change({ stops: [fresh], at: 0 })
  }
}

export const nameStop = (key: string, title: string) => {
  const index = trail.stops.findIndex((stop) => stop.key === key)
  if (index >= 0 && trail.stops[index]!.title !== title) changeStop(index, { title })
}

/** Without telling anyone, because it's called all the time and only going back needs it */
export const noteScroll = (scrollY: number) => {
  const stop = stopNow()
  // The page under a window doesn't scroll
  if (stop && !stop.isWindow) stop.scrollY = scrollY
}

export const keep = (name: string, value: number) => {
  const stop = stopNow()
  if (stop) changeStop(trail.at, { kept: { ...stop.kept, [name]: value } })
}

export const keptAt = (key: string, name: string) => trail.stops.find((stop) => stop.key === key)?.kept[name]

export type Way = { steps: number; address: string; title?: string }

const wayTo = (index: number): Way | undefined => {
  const stop = trail.stops[index]
  return stop && { steps: trail.at - index, address: stop.address, title: stop.title }
}

const before = (fits: (stop: Stop) => boolean) => trail.stops.slice(0, Math.max(trail.at, 0)).findLastIndex(fits)

/** The page the user was on before this one. Not a window that was open there, unless nothing else of it was. */
const wayBack = (): Way | undefined => {
  const here = stopNow()
  const last = before(({ page }) => page !== here?.page)
  const from = trail.stops[last]
  if (!from?.isWindow) return wayTo(last)
  const under = trail.stops.slice(0, last).findLastIndex((stop) => !stop.isWindow && stop.page === from.page)
  return wayTo(under >= 0 ? under : last)
}

/** Out of a window: to whatever page it was opened from */
export const wayOut = () => wayTo(before(({ isWindow }) => !isWindow))

/** The last time the user was on a page, if they were */
export const wayBackTo = (page: string) => wayTo(before((stop) => !stop.isWindow && stop.page === page))

export const sayAfter = ({ steps }: Way, said: string) => changeStop(trail.at - steps, { said })

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

let shownWay: Way | undefined
// The same object while nothing changed, as React expects
const readWay = () => {
  const way = wayBack()
  if (JSON.stringify(way) !== JSON.stringify(shownWay)) shownWay = way
  return shownWay
}

export const useWayBack = () => useSyncExternalStore(subscribe, readWay)
export const useSaid = () => useSyncExternalStore(subscribe, () => stopNow()?.said)
