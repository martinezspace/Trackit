import { useEffect, useState } from 'react'

type Place = { id: string; name: string }
type Props = { label: string; groups: { name: string; places: Place[] }[] }

/** What a long page has, on its left. The part being read stands out. Without room for it there's only the page. */
export const SideIndex = ({ label, groups }: Props) => {
  const [current, setCurrent] = useState<string>()
  const ids = groups.flatMap(({ places }) => places.map(({ id }) => id)).join(' ')

  useEffect(() => {
    // The one that crosses a line a third from the top
    const observer = new IntersectionObserver(
      (entries) => {
        const reached = entries.find(({ isIntersecting }) => isIntersecting)
        if (reached) setCurrent(reached.target.id)
      },
      { rootMargin: '-33% 0px -66% 0px' },
    )
    for (const id of ids.split(' ')) {
      const part = document.getElementById(id)
      if (part) observer.observe(part)
    }
    return () => observer.disconnect()
  }, [ids])

  const chosen = current ?? groups[0]?.places[0]?.id
  return (
    <nav className="sticky top-6 hidden max-h-[calc(100dvh-3rem)] content-start gap-6 self-start overflow-y-auto beside:grid" aria-label={label}>
      {groups.map(({ name, places }) => (
        <div key={name}>
          <p className="mb-1.5 font-semibold">{name}</p>
          {places.map((place) => (
            <a
              key={place.id}
              className="flex min-h-10 items-center rounded-lg px-3.5 py-1.5 leading-snug text-soft transition-colors hover:text-foreground aria-[current]:bg-secondary aria-[current]:font-semibold aria-[current]:text-foreground"
              href={`#${place.id}`}
              aria-current={place.id === chosen ? 'true' : undefined}
            >
              {place.name}
            </a>
          ))}
        </div>
      ))}
    </nav>
  )
}
