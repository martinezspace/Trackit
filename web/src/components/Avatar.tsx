const colours = [1, 2, 3, 4, 5].map((number) => `var(--chart-${number})`)

const sizes = {
  xs: 'size-6.5 text-xs',
  md: 'size-9 text-base',
  lg: 'size-16 text-[1.65rem] desktop:size-22 desktop:text-4xl',
}

/** The first letter of a person's name on a colour that stays theirs, as long as there are no pictures */
export const Avatar = ({ name, handle, size = 'md' }: { name: string; handle: string; size?: keyof typeof sizes }) => {
  const colour = colours[[...handle].reduce((sum, letter) => sum + letter.charCodeAt(0), 0) % colours.length]
  return (
    <span
      className={`grid shrink-0 place-items-center rounded-full font-semibold text-(--chart-ink) ${sizes[size]}`}
      style={{ background: colour }}
      aria-hidden
    >
      {name.trim().charAt(0).toUpperCase() || '?'}
    </span>
  )
}
