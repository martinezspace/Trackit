import { ChevronLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { Link, type To } from 'react-router'
import { usePhoneTop } from './phoneTop'

type Props = { to: To; text: string; state?: unknown; actions?: ReactNode }

/** The way back from a page inside a section, instead of its tabs. On a phone it's in the bar at the top. */
export const BackBar = ({ to, text, state, actions }: Props) => {
  const phoneTop = usePhoneTop()
  const link = (
    <Link
      className="-ml-1 inline-flex min-h-11 min-w-0 items-center gap-1.5 font-medium text-soft transition-colors hover:text-foreground"
      to={to}
      state={state}
    >
      <ChevronLeft className="shrink-0" size={18} aria-hidden />
      <span className="truncate">{text}</span>
    </Link>
  )
  if (phoneTop) return createPortal(link, phoneTop)
  return (
    <div className="flex h-12.5 items-center justify-between gap-4 border-b border-b-faint bg-sky-top px-4 desktop:h-15 desktop:px-7">
      {link}
      {actions && <div className="flex gap-2.5">{actions}</div>}
    </div>
  )
}
