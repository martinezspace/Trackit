const width = 108
const height = 30
const space = 3

/** A line without numbers, only to show the direction. */
export const Sparkline = ({ values }: { values: string[] }) => {
  const numbers = values.map(Number)
  if (numbers.length < 2) return null

  const lowest = Math.min(...numbers)
  const range = Math.max(...numbers) - lowest
  const points = numbers.map((value, index) => {
    const x = 1 + (index / (numbers.length - 1)) * (width - 2)
    // Something that never changed is a line through the middle
    const y = range === 0 ? height / 2 : height - space - ((value - lowest) / range) * (height - 2 * space)
    return `${x.toFixed(1)},${y.toFixed(1)}`
  })

  return (
    <svg className="inline-block fill-none stroke-soft stroke-[1.4]" width={width} height={height} aria-hidden>
      <polyline points={points.join(' ')} strokeLinejoin="round" />
    </svg>
  )
}
