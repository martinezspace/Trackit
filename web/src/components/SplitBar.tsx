type Props = {
  parts: { key: string; amount: number | null; colour: string }[]
  /** What they're parts of. What's left of it stays empty. */
  total: number | null
}

/** How much of a total several things take, as one thin line. The numbers under it say the same. */
export const SplitBar = ({ parts, total }: Props) => {
  const known = parts.map((part) => ({ ...part, amount: Math.max(part.amount ?? 0, 0) }))
  const rest = Math.max((total ?? 0) - known.reduce((sum, { amount }) => sum + amount, 0), 0)
  return (
    <div className="flex h-1.25 gap-0.5 overflow-hidden rounded-full" aria-hidden>
      {known.map(({ key, amount, colour }) => amount > 0 && <span key={key} style={{ flex: amount, background: colour }} />)}
      <span className="bg-track" style={{ flex: rest || (known.every(({ amount }) => amount === 0) ? 1 : 0) }} />
    </div>
  )
}
