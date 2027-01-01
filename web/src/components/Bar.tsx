type Props = {
  /** From 0 to 1. Unknown stays empty. */
  share: number | null
  /** The main colour without one */
  colour?: string
}

/** How much of something there is, as a thin line. The numbers next to it say the same. */
export const Bar = ({ share, colour = 'var(--primary)' }: Props) => (
  <span className="block h-1 overflow-hidden rounded-full bg-track" aria-hidden>
    <span
      className="block h-full rounded-full"
      style={{ width: `${Math.min(Math.max(share ?? 0, 0), 1) * 100}%`, background: colour }}
    />
  </span>
)
