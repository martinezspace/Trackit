const width = 150
const height = 38
const space = 4

/** A line without numbers, only to show the direction. */
export const Sparkline = ({ values }: { values: string[] }) => {
  const numbers = values.map(Number)
  if (numbers.length < 2) return null

  const lowest = Math.min(...numbers)
  const range = Math.max(...numbers) - lowest
  const points = numbers.map((value, index) => ({
    x: space + (index / (numbers.length - 1)) * (width - 2 * space),
    // Something that never changed is a line through the middle
    y: range === 0 ? height / 2 : height - space - ((value - lowest) / range) * (height - 2 * space),
  }))
  const last = points[points.length - 1]!

  return (
    <svg className="inline-block fill-none stroke-primary stroke-[1.8]" width={width} height={height} aria-hidden>
      <polyline points={points.map(({ x, y }) => `${x.toFixed(1)},${y.toFixed(1)}`).join(' ')} strokeLinejoin="round" />
      <circle className="fill-primary stroke-none" cx={last.x} cy={last.y} r={2.8} />
    </svg>
  )
}
