import type { ReactNode } from 'react'
import { Link, type To } from 'react-router'
import { roundTicks } from '@/lib/ticks'

export type BarItem = {
  key: string
  /** In full, such as "December 2026" */
  name: string
  /** Under the bar. Empty when there's no room for all of them. */
  short: string
  /** Null when there's nothing to show, or it isn't known */
  value: number | null
  /** The number in words, for the box over the bar */
  text: ReactNode
  /** What a screen reader says after the name */
  spoken: string
  /** The one the page is about. The others are quieter. */
  chosen?: boolean
  /** Opens its period */
  to?: To
  /** Not here yet, so there's only its place */
  future?: boolean
}

type Props = {
  label: string
  bars: BarItem[]
  /** Writes a number of the scale */
  scale: (value: number) => string
  className?: string
}

/** One sum for each month or year. Never for a value over time, which is a line. */
export const Bars = ({ label, bars, scale, className = 'h-47 desktop:h-60' }: Props) => {
  const values = bars.map(({ value }) => value ?? 0)
  const ticks = roundTicks(Math.min(...values), Math.max(...values))
  const [lowest, highest] = [ticks[0]!, ticks.at(-1)!]
  const span = highest - lowest || 1
  const at = (value: number) => `${((highest - value) / span) * 100}%`

  return (
    <div className={`relative pt-2 pr-12 pb-7 ${className}`}>
      <div className="relative h-full">
        {ticks.map((tick) => (
          <span
            key={tick}
            className={`absolute inset-x-0 border-t ${tick === 0 ? 'border-foreground/20' : 'border-foreground/9'}`}
            style={{ top: at(tick) }}
            aria-hidden
          >
            <span className="absolute top-0 left-full -translate-y-1/2 pl-2.5 text-[0.8125rem] whitespace-nowrap text-soft">{scale(tick)}</span>
          </span>
        ))}
        <ol className="absolute inset-0 flex" aria-label={label}>
          {bars.map((bar) => (
            <Column key={bar.key} bar={bar} at={at} span={span} many={bars.length > 6} />
          ))}
        </ol>
      </div>
    </div>
  )
}

type ColumnProps = { bar: BarItem; at: (value: number) => string; span: number; many: boolean }

const Column = ({ bar, at, span, many }: ColumnProps) => {
  const { name, short, value, text, spoken, chosen = false, to, future = false } = bar
  const colour = value !== null && value < 0 ? 'bg-loss' : 'bg-primary'
  const content = (
    <>
      {value !== null && value !== 0 && (
        <span
          className={`absolute left-1/2 w-[52%] max-w-6.5 -translate-x-1/2 transition-opacity ${value > 0 ? 'rounded-t-[4px]' : 'rounded-b-[4px]'} ${colour} ${chosen ? '' : 'opacity-55 group-hover:opacity-80'}`}
          style={{ top: at(Math.max(value, 0)), height: `max(${(Math.abs(value) / span) * 100}%, 2px)` }}
          aria-hidden
        />
      )}
      <span
        className={`absolute inset-x-0 top-full block truncate pt-2 text-center text-[0.8125rem] capitalize ${chosen ? 'font-semibold' : 'text-soft'} ${future ? 'opacity-50' : ''}`}
        aria-hidden
      >
        {/* Twelve months only fit on a phone as letters */}
        <span className={many ? 'max-desktop:hidden' : ''}>{short}</span>
        {many && <span className="desktop:hidden">{short.slice(0, 1)}</span>}
      </span>
    </>
  )
  if (future) {
    return (
      <li className="relative min-w-0 flex-1" aria-hidden>
        {content}
      </li>
    )
  }
  const whole = 'absolute inset-0 rounded-md'
  return (
    <li className="group relative min-w-0 flex-1">
      {to ? (
        <Link className={whole} to={to} aria-label={`${name}: ${spoken}`} aria-current={chosen || undefined} preventScrollReset>
          {content}
        </Link>
      ) : (
        // Tapping it on a phone shows its number, as pointing at it does on a computer
        <button type="button" className={`${whole} cursor-default`} aria-label={`${name}: ${spoken}`}>
          {content}
        </button>
      )}
      <span
        role="presentation"
        className="pointer-events-none absolute bottom-full left-1/2 z-10 hidden w-max max-w-60 -translate-x-1/2 rounded-lg border bg-popover px-3 py-2 text-sm shadow-md group-first:left-0 group-first:translate-x-0 group-last:right-0 group-last:left-auto group-last:translate-x-0 group-focus-within:block group-hover:block"
      >
        <span className="block font-semibold first-letter:uppercase">{name}</span>
        {text}
      </span>
    </li>
  )
}
