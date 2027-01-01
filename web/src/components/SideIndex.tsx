import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'

type Place = { id: string; name: string }
type Props = { label: string; groups: { name: string; places: Place[] }[] }

// A part is being read once its top is this close to the bar above the page
const readFrom = 180

/**
 * What a long page has, on its left. The part being read stands out, or the one that was pressed until the user scrolls:
 * the last parts can't reach the top of the screen. Without room for it there's only the page.
 */
export const SideIndex = ({ label, groups }: Props) => {
  const ids = groups.flatMap(({ places }) => places.map(({ id }) => id)).join(' ')
  const [current, setCurrent] = useState(ids.split(' ')[0])
  const pressed = useRef(false)

  useEffect(() => {
    const follow = () => {
      if (pressed.current) return
      const passed = ids.split(' ').filter((id) => (document.getElementById(id)?.getBoundingClientRect().top ?? Infinity) <= readFrom)
      setCurrent(passed.at(-1) ?? ids.split(' ')[0])
    }
    const release = () => {
      pressed.current = false
    }
    window.addEventListener('scroll', follow, { passive: true })
    for (const own of ['wheel', 'touchmove', 'keydown', 'pointerdown']) window.addEventListener(own, release, { passive: true })
    return () => {
      window.removeEventListener('scroll', follow)
      for (const own of ['wheel', 'touchmove', 'keydown', 'pointerdown']) window.removeEventListener(own, release)
    }
  }, [ids])

  return (
    <nav className="sticky top-24 hidden max-h-[calc(100dvh-7rem)] content-start gap-6 self-start overflow-y-auto beside:grid" aria-label={label}>
      {groups.map(({ name, places }) => (
        <div key={name}>
          <p className="mb-1.5 font-semibold">{name}</p>
          {places.map((place) => (
            <Link
              key={place.id}
              className="flex min-h-10 items-center rounded-lg px-3.5 py-1.5 leading-snug text-soft transition-colors hover:bg-accent hover:text-foreground aria-[current]:bg-secondary aria-[current]:font-semibold aria-[current]:text-foreground"
              to={{ hash: place.id }}
              // Going back should leave the page, not step through its parts
              replace
              aria-current={place.id === current ? 'true' : undefined}
              onClick={() => {
                pressed.current = true
                setCurrent(place.id)
              }}
            >
              {place.name}
            </Link>
          ))}
        </div>
      ))}
    </nav>
  )
}
