import type { ReactNode } from 'react'
import { useFormat } from '@/lib/format'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { placeSlices } from './circle'
import { useMainCurrency } from '@/lib/mainCurrency'

export type Part = { id: string; name: string; shortName: string; value: number; colour: string; logo?: ReactNode }

type Props = {
  parts: Part[]
  /** What's written in the middle while nothing is highlighted, an amount */
  total: string | null
  /** Written in the middle instead of the total, when the parts are shares and not amounts */
  middle?: { value: string; label: string }
  highlighted?: string
  onHighlight: (id?: string) => void
  onSelect?: (id: string) => void
}

/** How the total is split. The table below has the same numbers, so screen readers skip this. */
export const SplitCircle = ({ parts, total, middle, highlighted, onHighlight, onSelect }: Props) => {
  const format = useFormat()
  const currency = useMainCurrency()
  const isDesktop = useIsDesktop()

  const size = isDesktop ? 222 : 190
  const thickness = isDesktop ? 24 : 19
  const radius = (size - thickness) / 2
  const sum = parts.reduce((all, { value }) => all + value, 0)
  const { placed, named } = placeSlices(
    parts.map((part) => ({ ...part, share: part.value / sum })),
    size,
  )
  const gap = parts.length > 1 ? 0.5 : 0
  const shown = placed.find(({ id }) => id === highlighted)

  return (
    <div className="relative my-11 shrink-0" style={{ width: size, height: size }} aria-hidden>
      <svg className="-rotate-90 overflow-visible" width={size} height={size} fill="none">
        {placed.map(({ id, share, start, colour }) => (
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
            strokeDashoffset={-start * 100}
            onPointerEnter={() => onHighlight(id)}
            onPointerLeave={() => onHighlight()}
            onClick={() => onSelect?.(id)}
          />
        ))}
      </svg>

      <div className="pointer-events-none absolute inset-8 grid place-content-center justify-items-center text-center">
        {middle ? (
          <>
            <p className="text-[1.6rem] leading-tight font-medium tracking-tight">
              {shown ? format.share(shown.share) : middle.value}
            </p>
            <p className="max-w-36 truncate text-sm text-foreground/75">{shown ? shown.name : middle.label}</p>
          </>
        ) : (
          <>
            <p className="text-[1.6rem] leading-tight font-medium tracking-tight">
              {format.money(shown ? shown.value : total, 0)}
            </p>
            <p className="max-w-36 text-sm text-foreground/75">
              {shown ? `${shown.name}, ${format.share(shown.share)}` : currency}
            </p>
          </>
        )}
      </div>

      {named.map(({ id, shortName, share, side, x, y, logo }) => (
        <div
          key={id}
          className={`pointer-events-none absolute flex -translate-y-1/2 items-center gap-1.5 text-sm leading-tight ${side === 'left' ? '-translate-x-full flex-row-reverse text-right' : ''}`}
          style={{ left: x, top: y }}
        >
          {isDesktop && logo}
          <div>
            <p className="max-w-24 truncate font-semibold">{shortName}</p>
            <p className="text-foreground/75">{format.share(share)}</p>
          </div>
        </div>
      ))}
    </div>
  )
}
