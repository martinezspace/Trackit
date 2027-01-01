import { ChevronRight } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link, type To } from 'react-router'

/** A panel's way to more, next to its title */
export const PanelLink = ({ to, state, children }: { to: To; state?: unknown; children: ReactNode }) => (
  <Link className="-my-1.5 inline-flex min-h-11 items-center gap-0.5 font-semibold text-primary hover:underline desktop:min-h-9" to={to} state={state}>
    {children}
    <ChevronRight size={17} aria-hidden />
  </Link>
)
