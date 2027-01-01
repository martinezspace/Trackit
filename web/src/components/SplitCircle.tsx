import { useFormat } from '@/lib/format'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { useWidth } from '@/lib/useWidth'
import { placeSlices, sharesOf } from './circle'
import { Ring, type Highlighting, type Part } from './Ring'

type Props = Highlighting & {
  parts: Part[]
  total: string | null
  middle?: { value: string; label: string }
}

const places = { left: '-translate-x-full flex-row-reverse text-right', right: '', below: '-translate-x-1/2' }

/** How a total is split, with the names of the parts around the circle. */
export const SplitCircle = ({ parts, total, middle, highlighted, onHighlight, onSelect }: Props) => {
  const format = useFormat()
  const isDesktop = useIsDesktop()
  const { width, ref } = useWidth(400)
  // The circle gives some of its room to long names
  const [sizes, height] = isDesktop ? [[190, 174, 160, 146], 290] : [[156, 144, 132], 248]
  const shares = sharesOf(parts)
  const placedIn = (size: number) => ({ size, ...placeSlices(shares, { width, height, size }) })
  const { named, centre, size } = sizes.map(placedIn).find(({ fits }) => fits) ?? placedIn(sizes.at(-1)!)

  return (
    <div ref={ref} className="relative w-full overflow-hidden" style={{ height }} aria-hidden>
      <div className="absolute" style={{ left: centre.x - size / 2, top: centre.y - size / 2 }}>
        <Ring
          parts={parts}
          size={size}
          thickness={20}
          total={total}
          middle={middle}
          highlighted={highlighted}
          onHighlight={onHighlight}
          onSelect={onSelect}
        />
      </div>
      {named.map(({ id, shortName, share, side, x, y, room, logo }) => (
        <div
          key={id}
          className={`pointer-events-none absolute flex -translate-y-1/2 items-center gap-2 text-sm leading-tight transition-opacity ${places[side]} ${highlighted !== undefined && highlighted !== id && parts.some((part) => part.id === highlighted) ? 'opacity-50' : ''}`}
          style={{ left: x, top: y }}
        >
          {logo}
          <div>
            <p className="truncate font-semibold" style={{ maxWidth: room }}>
              {shortName}
            </p>
            <p className="text-soft">{format.share(share)}</p>
          </div>
        </div>
      ))}
    </div>
  )
}
