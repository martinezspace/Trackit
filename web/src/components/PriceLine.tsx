import type { PriceDay } from '@/lib/prices'

type Props = {
  days: PriceDay[]
  /** A day with a circle on the line, in this colour */
  mark?: { date: string; colour: string }
  className: string
}

// The line is stretched to its place, and its own thickness isn't
const width = 1000
const height = 100

/** How a price went, without numbers. They're next to it. */
export const PriceLine = ({ days, mark, className }: Props) => {
  const prices = days.map(({ price }) => Number(price))
  if (prices.length < 2) return <div className={className} />

  const lowest = Math.min(...prices)
  const range = Math.max(...prices) - lowest
  const xOf = (index: number) => index / (prices.length - 1)
  // Something that never changed is a line through the middle
  const yOf = (price: number) => (range === 0 ? 0.5 : 1 - (price - lowest) / range)
  const line = prices.map((price, index) => `${(xOf(index) * width).toFixed(1)},${(yOf(price) * height).toFixed(1)}`).join(' ')
  const marked = mark ? days.findIndex(({ date }) => date === mark.date) : -1

  return (
    // Room at the edges for half of the circle
    <div className={`p-1.5 ${className}`} aria-hidden>
      <div className="relative size-full">
        <svg className="size-full overflow-visible" viewBox={`0 0 ${width} ${height}`} preserveAspectRatio="none" fill="none">
          <polyline
            points={line}
            stroke="var(--soft)"
            strokeWidth={1.75}
            strokeLinejoin="round"
            strokeLinecap="round"
            vectorEffect="non-scaling-stroke"
          />
        </svg>
        {mark && marked >= 0 && (
          <span
            className="absolute size-3 -translate-1/2 rounded-full border-[2.5px] bg-background"
            style={{ left: `${xOf(marked) * 100}%`, top: `${yOf(prices[marked]!) * 100}%`, borderColor: mark.colour }}
          />
        )}
      </div>
    </div>
  )
}
