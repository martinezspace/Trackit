import { useState } from 'react'
import { Link } from 'react-router'
import { useFormat } from '@/lib/format'
import { PriceLink } from './PriceLink'
import { Ring, type Part } from './Ring'
import { sharesOf } from './circle'

export type LinkedPart = Part & {
  to?: string
  /** An instrument whose price it shows and opens */
  priceOf?: string
  /** Opens something about it, such as a list of everything that's in it */
  onOpen?: () => void
}

type Props = {
  parts: LinkedPart[]
  total: string | null
  /** In the middle instead of the total. The list then has only shares. */
  middle?: { value: string; label: string }
}

/** A circle with everything in it listed beside it. Pointing at one of them shows it in the middle. */
export const PartList = ({ parts, total, middle }: Props) => {
  const format = useFormat()
  const [highlighted, setHighlighted] = useState<string>()

  return (
    <div className="@container">
      <div className="grid items-center justify-items-center gap-x-7 gap-y-4 @[27rem]:grid-cols-[auto_minmax(0,1fr)]">
        <Ring parts={parts} size={168} total={total} middle={middle} highlighted={highlighted} onHighlight={setHighlighted} />
        <ul className="w-full divide-y">
          {sharesOf(parts).map(({ id, name, value, share, colour, to, priceOf, onOpen }) => {
            const content = (
              <>
                <span className="size-2.5 shrink-0 rounded-full" style={{ background: colour }} aria-hidden />
                <span className="min-w-0 flex-1 truncate">{name}</span>{' '}
                {!middle && (
                  <>
                    <span className="font-semibold">{format.money(value)}</span>{' '}
                  </>
                )}
                <span className={middle ? 'font-semibold' : 'w-13 text-right text-sm text-muted-foreground'}>{format.share(share)}</span>
              </>
            )
            const row = 'flex min-h-11 items-center gap-2.5 desktop:min-h-9.5'
            return (
              <li
                key={id}
                className={`transition-opacity ${highlighted !== undefined && highlighted !== id ? 'opacity-50' : ''}`}
                onPointerEnter={() => setHighlighted(id)}
                onPointerLeave={() => setHighlighted(undefined)}
              >
                {to ? (
                  <Link className={`${row} hover:underline`} to={to}>
                    {content}
                  </Link>
                ) : priceOf ? (
                  <PriceLink className={`${row} hover:underline`} id={priceOf}>
                    {content}
                  </PriceLink>
                ) : onOpen ? (
                  <button type="button" className={`${row} w-full text-left hover:underline`} onClick={onOpen}>
                    {content}
                  </button>
                ) : (
                  <div className={row}>{content}</div>
                )}
              </li>
            )
          })}
        </ul>
      </div>
    </div>
  )
}
