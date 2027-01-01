import { useEffect, useLayoutEffect } from 'react'
import { ScrollRestoration, useLocation, useMatches, useNavigationType } from 'react-router'
import { arrive, noteScroll, stopNow } from '@/lib/trail'

const longestWait = 3000
// The user's own scrolling is never fought with
const own = ['wheel', 'touchstart', 'pointerdown', 'keydown'] as const

/** Scrolls there as soon as the page is long enough, because what's on it can still be loading */
const scrollWhenLongEnough = (scrollY: number) => {
  const reached = () => {
    window.scrollTo(0, scrollY)
    return Math.abs(window.scrollY - scrollY) < 2
  }
  if (reached()) return () => undefined

  const observer = new ResizeObserver(() => reached() && stop())
  const timer = setTimeout(() => stop(), longestWait)
  const stop = () => {
    observer.disconnect()
    clearTimeout(timer)
    for (const each of own) window.removeEventListener(each, stop)
  }
  for (const each of own) window.addEventListener(each, stop, { passive: true })
  observer.observe(document.body)
  return stop
}

/**
 * Writes down where the user goes, and keeps their place: a new page starts at its top, going back leads to where they
 * were on it, and opening or closing a window doesn't move the page under it.
 */
export const KeepPlace = () => {
  const { key, pathname, search } = useLocation()
  const action = useNavigationType()
  // Layouts have no address of their own. The first that has one is the page, and any after it a window over it.
  const page = useMatches().find((match) => match.pathname !== '/')?.pathname ?? '/'
  const isWindow = page !== pathname || new URLSearchParams(search).has('price')

  useEffect(() => {
    const note = () => noteScroll(window.scrollY)
    window.addEventListener('scroll', note, { passive: true })
    return () => window.removeEventListener('scroll', note)
  }, [])

  // ScrollRestoration, being inside, has already scrolled. Nothing was drawn yet, so nobody sees it corrected.
  useLayoutEffect(() => {
    const from = stopNow()
    const scrolledTo = from?.scrollY ?? 0
    arrive({ key, page, address: pathname + search, isWindow }, action)
    if (!from || from.key === key) return
    if (from.page === page && (from.isWindow || isWindow)) {
      window.scrollTo(0, scrolledTo)
      noteScroll(scrolledTo)
    } else if (action === 'POP') return scrollWhenLongEnough(stopNow()?.scrollY ?? 0)
  }, [key, page, pathname, search, isWindow, action])

  return <ScrollRestoration />
}
