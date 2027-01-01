import type { ReactNode } from 'react'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { sharesOf } from './circle'

export type Part = {
  id: string
  name: string
  /** For the place around a circle, such as a ticker */
  shortName: string
  value: number
  colour: string
  logo?: ReactNode
}

export type Highlighting = {
  highlighted?: string
  onHighlight?: (id?: string) => void
  onSelect?: (id: string) => void
}

type Props = Highlighting & {
  parts: Part[]
  size: number
  thickness?: number
  /** What's written in the middle while nothing is highlighted, an amount */
  total: string | null
  /** Written in the middle instead of the total, when the parts are shares and not amounts */
  middle?: { value: string; label: string }
}

/** How a total is split. The same numbers are always listed next to it, so screen readers skip this. */
export const Ring = ({ parts, size, thickness = 18, total, middle, highlighted, onHighlight, onSelect }: Props) => {
  const format = useFormat()
  const currency = useMainCurrency()
  const radius = (size - thickness) / 2
  const slices = sharesOf(parts)
  const starts = slices.map((_, index) => slices.slice(0, index).reduce((all, { share }) => all + share, 0))
  const gap = parts.length > 1 ? 0.45 : 0
  const shown = slices.find(({ id }) => id === highlighted)
  // Too little room for more than the number
  const small = size < 120

  return (
    <div className="relative shrink-0" style={{ width: size, height: size }} aria-hidden>
      <svg className="block -rotate-90" width={size} height={size} fill="none">
        {slices.map(({ id, share, colour }, index) => (
          <circle
            key={id}
            className={`transition-opacity ${onSelect ? 'cursor-pointer' : ''} ${shown && shown.id !== id ? 'opacity-30' : ''}`}
            cx={size / 2}
            cy={size / 2}
            r={radius}
            stroke={colour}
            strokeWidth={thickness}
            pathLength={100}
            strokeDasharray={`${Math.max(share * 100 - gap, 0.3)} 100`}
            strokeDashoffset={-starts[index]! * 100}
            onPointerEnter={() => onHighlight?.(id)}
            onPointerLeave={() => onHighlight?.()}
            onClick={() => onSelect?.(id)}
          />
        ))}
      </svg>
      <div
        className="pointer-events-none absolute grid place-content-center justify-items-center text-center leading-snug"
        style={{ inset: thickness + 6 }}
      >
        <p className={small ? 'text-[1.05rem] font-semibold' : 'text-[1.4rem] leading-tight font-medium tracking-tight'}>
          {middle ? (shown ? format.share(shown.share) : middle.value) : format.money(shown ? shown.value : total, 0)}
        </p>
        {small ? null : shown ? (
          <>
            <p className="max-w-full truncate text-sm">{shown.shortName}</p>
            {!middle && <p className="text-sm text-muted-foreground">{format.share(shown.share)}</p>}
          </>
        ) : (
          <p className="max-w-full truncate text-sm text-muted-foreground">{middle?.label ?? currency}</p>
        )}
      </div>
    </div>
  )
}
