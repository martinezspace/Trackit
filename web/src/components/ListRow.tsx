import type { ReactNode } from 'react'
import { Link, type To } from 'react-router'

type Props = {
  /** A logo, a picture or an icon before the name */
  icon?: ReactNode
  name: ReactNode
  detail?: ReactNode
  /** Quiet, before the value */
  aside?: ReactNode
  value?: ReactNode
  /** Under the value */
  note?: ReactNode
  tone?: string
  /** A button or a link at the end */
  action?: ReactNode
  to?: To
  state?: unknown
  /** Lower, for a short list next to others */
  tight?: boolean
  label?: string
}

/** A name with what it's worth or what can be done with it. Put it in a `<ul className="divide-y">`. */
export const ListRow = ({ icon, name, detail, aside, value, note, tone = '', action, to, state, tight = false, label }: Props) => {
  const row = `flex items-center gap-3 ${tight ? 'min-h-11' : 'min-h-13 py-1.5'}`
  const content = (
    <>
      {icon}
      {/* The spaces keep the words apart for screen readers, and blocks don't show them */}
      <span className="grid min-w-0 flex-1 leading-snug">
        <span className="truncate font-medium">{name}</span>{' '}
        {detail && <span className="text-sm break-words text-muted-foreground">{detail}</span>}
      </span>{' '}
      {aside && <span className="shrink-0 text-sm text-muted-foreground">{aside}</span>}{' '}
      {value !== undefined && (
        <span className="grid shrink-0 text-right leading-snug whitespace-nowrap">
          <span className={`font-semibold ${tone}`}>{value}</span> {note && <span className="text-sm text-muted-foreground">{note}</span>}
        </span>
      )}
    </>
  )
  return (
    <li className={action ? 'flex items-center gap-3' : ''} aria-label={label}>
      {to ? (
        <Link
          className={`${row} -mx-2.5 min-w-0 flex-1 rounded-lg px-2.5 transition-colors hover:bg-accent`}
          to={to}
          state={state}
          preventScrollReset={typeof to !== 'string'}
        >
          {content}
        </Link>
      ) : (
        <div className={`${row} min-w-0 flex-1`}>{content}</div>
      )}
      {action}
    </li>
  )
}
