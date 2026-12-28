import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { useTranslation } from 'react-i18next'
import { createPath, useHref, useLocation, useNavigate } from 'react-router'
import { Button } from '@/components/ui/button'
import { wantsLessMotion } from '@/lib/motion'

export type TourStep = {
  /** The part of the page it's about is marked with this in data-tour */
  name: string
  path: string
  /** What the menu calls that page */
  place: string
  title: string
  text: string
  /** A choice to press on that page first, as a selector. Left alone when it's already chosen. */
  press?: string
}

type Props = { steps: TourStep[]; finish: string; onClose: (finished: boolean) => void }

type Box = { top: number; left: number; width: number; height: number }

const gap = 12
/** The bar at the top of a phone, which stays while the page moves */
const topSpace = 72
const travel = 900

/** Where something is in the page, so that scrolling doesn't change it */
const boxOf = (element: Element): Box => {
  const { top, left, width, height } = element.getBoundingClientRect()
  return { top: top + window.scrollY, left, width, height }
}

const towards = (from: Box, to: Box, part: number): Box => ({
  top: from.top + (to.top - from.top) * part,
  left: from.left + (to.left - from.left) * part,
  width: from.width + (to.width - from.width) * part,
  height: from.height + (to.height - from.height) * part,
})

const keyOf = ({ top, left, width, height }: Box) => [top, left, width, height].map(Math.round).join(' ')

/** Waits, unless the step is left meanwhile. */
const wait = (ms: number, signal: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    const stop = () => reject(signal.reason)
    if (signal.aborted) return stop()
    signal.addEventListener('abort', stop, { once: true })
    setTimeout(resolve, wantsLessMotion() ? 0 : ms)
  })

/** Asks again until there's an answer, or gives up. */
const until = async <Found,>(find: () => Found | null | undefined | false, limit: number, signal: AbortSignal) => {
  const end = Date.now() + limit
  for (;;) {
    const found = find()
    if (found) return found
    if (Date.now() > end) return undefined
    await new Promise((resolve) => setTimeout(resolve, 50))
    if (signal.aborted) throw signal.reason
  }
}

/** Nothing moved for a moment: the page has loaded, or stopped scrolling. */
const settled = async (read: () => string, signal: AbortSignal) => {
  let before = ''
  let same = 0
  await until(() => {
    const now = read()
    same = now === before ? same + 1 : 0
    before = now
    return same >= 2
  }, 2000, signal)
}

/** Under the part it explains, else above or beside it, or in the corner of a part that fills the screen. */
const cardPlace = (box: Box | undefined, height: number, width: number) => {
  const { innerHeight, innerWidth } = window
  const bottom = innerHeight - height - gap
  if (!box) return { top: Math.max(gap, bottom / 2), left: Math.max(gap, (innerWidth - width) / 2) }
  const top = box.top - window.scrollY
  const inside = (left: number) => Math.max(gap, Math.min(left, innerWidth - width - gap))
  if (top + box.height + gap <= bottom) return { top: top + box.height + gap, left: inside(box.left) }
  if (top - height - gap >= gap) return { top: top - height - gap, left: inside(box.left) }
  const before = box.left - width - gap
  if (before >= gap) return { top: Math.max(gap, top), left: before }
  return { top: Math.max(gap, bottom), left: inside(box.left + box.width - width - gap) }
}

const isVisible = (element: Element) => element.getBoundingClientRect().width > 0

/** The menu's link to a page. There are two menus, and only one is on the screen. */
const menuLink = (href: string) => {
  const plain = (address: string) => address.replace(/\/$/, '')
  const links = [...document.querySelectorAll<HTMLAnchorElement>('nav a[href]')].filter(
    (link) => plain(new URL(link.href).pathname) === plain(href),
  )
  return links.find(isVisible) ?? links[0]
}

/**
 * Leads through the app. A pointer travels to what has to be pressed and presses it, then the light moves on to the
 * part that the step is about, so that it's clear how to get there again.
 */
export const Tour = ({ steps, finish, onClose }: Props) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const [index, setIndex] = useState(0)
  const [arrived, setArrived] = useState(false)
  const step = steps[index]!
  const href = useHref(step.path)
  const isLast = index === steps.length - 1

  const frame = useRef<HTMLDivElement>(null)
  const light = useRef<HTMLDivElement>(null)
  const pointer = useRef<HTMLDivElement>(null)
  const card = useRef<HTMLDialogElement>(null)
  /** What the light is on. It may appear later, or be drawn again. */
  const target = useRef<() => Element | null | undefined>(() => null)
  const address = useRef('')
  useEffect(() => {
    address.current = createPath({ pathname: location.pathname })
  }, [location.pathname])

  // The light and the card follow what they belong to, also while charts and numbers load around it
  useEffect(() => {
    let request: number
    let last = performance.now()
    // It starts as large as the screen and closes in
    let box: Box = { top: window.scrollY, left: 0, width: window.innerWidth, height: window.innerHeight }
    const follow = (now: number) => {
      const element = target.current()
      const goal = element ? boxOf(element) : undefined
      if (goal) box = towards(box, goal, wantsLessMotion() ? 1 : 1 - Math.exp(-(now - last) / 150))
      last = now
      if (light.current) {
        Object.assign(light.current.style, {
          transform: `translate(${box.left}px, ${box.top - window.scrollY}px)`,
          width: `${box.width}px`,
          height: `${box.height}px`,
        })
      }
      if (card.current) {
        const { top, left } = cardPlace(goal, card.current.offsetHeight, card.current.offsetWidth)
        Object.assign(card.current.style, { top: `${top}px`, left: `${left}px` })
      }
      request = requestAnimationFrame(follow)
    }
    request = requestAnimationFrame(follow)
    return () => cancelAnimationFrame(request)
  }, [])

  useEffect(() => {
    const leaving = new AbortController()
    const { signal } = leaving

    const scrollTo = async (element: Element, spaceBelow: number) => {
      const { top, height } = boxOf(element)
      const free = window.innerHeight - height - spaceBelow - gap
      window.scrollTo({ top: top - Math.max(topSpace, free / 2), behavior: wantsLessMotion() ? 'auto' : 'smooth' })
      await settled(() => String(window.scrollY), signal)
    }

    const press = async (element: HTMLElement) => {
      const { top, bottom } = element.getBoundingClientRect()
      target.current = () => element
      if (top < 0 || bottom > window.innerHeight) await scrollTo(element, 0)
      const box = element.getBoundingClientRect()
      const hand = pointer.current
      if (hand) {
        hand.dataset.shown = 'true'
        hand.style.transform = `translate(${box.left + Math.min(box.width / 2, 90)}px, ${box.top + box.height / 2}px)`
        await wait(travel, signal)
        hand.dataset.pressing = 'true'
        await wait(350, signal)
      }
      element.click()
      if (hand) {
        delete hand.dataset.pressing
        await wait(250, signal)
        delete hand.dataset.shown
      }
    }

    const lead = async () => {
      if (address.current !== step.path) {
        const link = menuLink(href)
        if (link) await press(link)
        // Not in the menu, or the menu led somewhere else
        if (!(await until(() => address.current === step.path, 300, signal))) void navigate(step.path)
      }
      if (step.press) {
        const choice = await until(() => document.querySelector<HTMLElement>(step.press!), 1500, signal)
        if (choice && choice.getAttribute('aria-pressed') !== 'true') await press(choice)
      }
      const find = () => document.querySelector(`[data-tour="${step.name}"]`)
      const part = await until(find, 6000, signal)
      if (part) {
        await settled(() => keyOf(boxOf(find() ?? part)), signal)
        target.current = find
        await scrollTo(find() ?? part, card.current?.offsetHeight ?? 0)
        await wait(250, signal)
      } else {
        target.current = () => null
      }
      setArrived(true)
    }

    lead().catch((reason) => {
      if (!signal.aborted) throw reason
    })
    return () => leaving.abort()
  }, [step, href, navigate])

  useEffect(() => {
    // The card can't be read while it's on its way
    ;(arrived ? card : frame).current?.focus({ preventScroll: true })
  }, [arrived, index])

  useEffect(() => {
    const closeOnEscape = ({ key }: KeyboardEvent) => key === 'Escape' && onClose(false)
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [onClose])

  // The page behind can't be used meanwhile, not even with a keyboard
  useEffect(() => {
    const page = document.getElementById('root')
    if (page) page.inert = true
    return () => {
      if (page) page.inert = false
    }
  }, [])

  const goTo = (next: number) => {
    // The pointer sets off from where the user's eyes are
    const from = card.current?.getBoundingClientRect()
    if (from && pointer.current) pointer.current.style.transform = `translate(${from.right - 60}px, ${from.bottom - 40}px)`
    setArrived(false)
    setIndex(next)
  }

  return createPortal(
    <div ref={frame} className="fixed inset-0 z-50 overflow-hidden outline-none" tabIndex={-1}>
      <div
        ref={light}
        className="absolute top-0 left-0 rounded-xl shadow-[0_0_0_500vmax_rgb(0_0_0/0.55)] outline-2 outline-offset-2 outline-primary"
        aria-hidden
      />
      <dialog
        open
        ref={card}
        // Without transition-none it's hidden for one more frame, and what's hidden can't be focused
        className={`absolute m-0 grid transition-none w-[min(22rem,calc(100vw-1.5rem))] gap-3 rounded-xl bg-popover p-5 text-popover-foreground shadow-xl outline-none ${
          arrived ? 'animate-in duration-300 fade-in-0 slide-in-from-bottom-3' : 'invisible'
        }`}
        aria-modal
        aria-label={step.title}
        aria-busy={!arrived}
        tabIndex={-1}
      >
        <div className="flex gap-1" aria-hidden>
          {steps.map(({ name }, each) => (
            <span key={name} className={`h-1 flex-1 rounded-full ${each <= index ? 'bg-primary' : 'bg-muted'}`} />
          ))}
        </div>
        <p className="flex justify-between text-sm text-muted-foreground">
          <span className="font-semibold text-primary">{step.place}</span>
          {t('tour.step', { step: index + 1, count: steps.length })}
        </p>
        <h2 className="text-lg font-semibold">{step.title}</h2>
        <p>{step.text}</p>
        <div className="mt-1 flex items-center gap-2">
          {!isLast && (
            <Button variant="ghost" className="-ml-3 px-3 text-muted-foreground" onClick={() => onClose(false)}>
              {t('tour.skip')}
            </Button>
          )}
          <span className="flex-1" />
          {index > 0 && (
            <Button variant="outline" onClick={() => goTo(index - 1)}>
              {t('tour.back')}
            </Button>
          )}
          <Button onClick={() => (isLast ? onClose(true) : goTo(index + 1))}>{isLast ? finish : t('tour.next')}</Button>
        </div>
      </dialog>
      <Pointer ref={pointer} />
    </div>,
    document.body,
  )
}

/** An arrow with a mouse, a fingertip on a phone */
const Pointer = ({ ref }: { ref: React.Ref<HTMLDivElement> }) => (
  <div
    ref={ref}
    // It sets off from the middle, and moves only by this
    style={{ transform: 'translate(50vw, 50vh)' }}
    className="group/hand absolute top-0 left-0 opacity-0 transition-[transform,opacity] duration-[850ms,250ms] ease-in-out data-shown:opacity-100"
    aria-hidden
  >
    <span className="absolute -top-6 -left-6 size-12 scale-0 rounded-full bg-primary/40 transition-transform duration-300 group-data-pressing/hand:scale-100" />
    <span className="absolute -top-4 -left-4 size-8 rounded-full border-2 border-white bg-primary/80 shadow-lg transition-transform duration-150 group-data-pressing/hand:scale-75 desktop:hidden" />
    <svg
      className="absolute -top-1 -left-1 hidden size-9 drop-shadow-lg transition-transform duration-150 group-data-pressing/hand:scale-80 desktop:block"
      viewBox="0 0 24 24"
    >
      <path d="M4 2.5 19.5 12l-6.8 1.5L9 20.5Z" fill="#111" stroke="#fff" strokeWidth="1.6" strokeLinejoin="round" />
    </svg>
  </div>
)
