/** Stands in for a logo, with the instrument's colour from the circle chart when it has one there. */
export const InstrumentTile = ({ name, colour }: { name: string; colour?: string }) => (
  <span
    className="grid size-9 shrink-0 place-items-center rounded-lg border-2 border-transparent bg-secondary text-sm font-semibold text-secondary-foreground"
    style={{ borderColor: colour }}
    aria-hidden
  >
    {name.charAt(0).toUpperCase()}
  </span>
)
