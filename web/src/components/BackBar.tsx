import { ChevronLeft } from 'lucide-react'
import type { MouseEvent, ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { Link, useNavigate, type To } from 'react-router'
import { useWayBack } from '@/lib/trail'
import { usePhoneTop } from './phoneTop'

type Props = {
  /** One step up, for who came straight to this page. Everyone else goes back to where they came from. */
  to: To
  text: string
  actions?: ReactNode
}

/** The way back from a page inside a section, instead of its tabs. On a phone it's in the bar at the top. */
export const BackBar = ({ to, text, actions }: Props) => {
  const phoneTop = usePhoneTop()
  const navigate = useNavigate()
  const way = useWayBack()

  // Really back, so that the page is as it was left. It's still a link, to open in another tab.
  const goBack = (event: MouseEvent) => {
    if (!way || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
    event.preventDefault()
    void navigate(-way.steps)
  }

  const link = (
    <Link
      className="-ml-1 inline-flex min-h-11 min-w-0 items-center gap-1.5 font-medium text-soft transition-colors hover:text-foreground"
      to={way?.address ?? to}
      onClick={goBack}
    >
      <ChevronLeft className="shrink-0" size={18} aria-hidden />
      <span className="truncate">{way?.title ?? text}</span>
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
