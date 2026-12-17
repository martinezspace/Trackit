/** Stands in for a logo, with the instrument's colour from the circle chart when it has one there. */
export const InstrumentTile = ({ name, colour, large = false }: { name: string; colour?: string; large?: boolean }) => (
  <span
    className={`grid shrink-0 place-items-center border-2 border-transparent bg-secondary font-semibold text-secondary-foreground ${large ? 'size-13.5 rounded-xl text-2xl' : 'size-9 rounded-lg text-sm'}`}
    style={{ borderColor: colour }}
    aria-hidden
  >
    {name.charAt(0).toUpperCase()}
  </span>
)
