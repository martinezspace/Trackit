type Props = { letters: string; colour: string; small?: boolean }

/** A bank's or a broker's initials on its colour. The name is always written next to it. */
export const Initials = ({ letters, colour, small = false }: Props) => (
  <span
    className={`grid shrink-0 place-items-center font-semibold text-white ${small ? 'size-6.5 rounded-sm text-[0.65rem]' : 'size-9 rounded-lg text-sm'} ${colour}`}
    aria-hidden
  >
    {letters}
  </span>
)
