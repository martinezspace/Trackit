import type { ReactNode } from 'react'
import { Link, useLocation, type To } from 'react-router'

export type Tab = {
  path: string
  text: string
  to?: To
  /** Next to its name, such as how many are new */
  count?: ReactNode
}

type Props = {
  label: string
  tabs: Tab[]
  /** Before the tabs, where the bar at the top of a phone doesn't have it */
  start?: ReactNode
  /** On the right */
  actions?: ReactNode
}

/** The pages of a section, at its top. On a phone they stay in one row, which scrolls. */
export const Tabs = ({ label, tabs, start, actions }: Props) => {
  const { pathname } = useLocation()
  // Windows over a page have an address under it, and the first tab's address begins the others' too
  const current = tabs.findLast(({ path }) => pathname === path || pathname.startsWith(`${path}/`))
  return (
    <div className="flex h-12.5 items-stretch border-b border-b-faint bg-sky-top px-4 desktop:h-15 desktop:px-7">
      {start && <div className="mr-5.5 flex shrink-0 items-center border-r pr-5 empty:hidden max-desktop:hidden">{start}</div>}
      <nav className="flex min-w-0 flex-1 gap-5.5 overflow-x-auto [scrollbar-width:none] desktop:gap-7.5" aria-label={label}>
        {tabs.map(({ path, text, to = path, count }) => (
          <Link
            key={path}
            className="relative inline-flex shrink-0 items-center gap-2 text-soft transition-colors hover:text-foreground aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:after:absolute aria-[current]:after:inset-x-0 aria-[current]:after:bottom-0 aria-[current]:after:h-0.75 aria-[current]:after:bg-primary"
            to={to}
            aria-current={path === current?.path ? 'page' : undefined}
          >
            <span className="steady" data-text={text}>
              {text}
            </span>
            {count}
          </Link>
        ))}
      </nav>
      {actions && <div className="flex items-center gap-2.5 max-desktop:hidden">{actions}</div>}
    </div>
  )
}
