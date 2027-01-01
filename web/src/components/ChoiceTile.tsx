import type { ComponentProps, ReactNode } from 'react'

type Props = Omit<ComponentProps<'input'>, 'type'> & {
  /** A logo or a picture. Without one it has a dot, as a list of answers does. */
  icon?: ReactNode
  title: string
  subtitle?: string
}

export const tile =
  'flex min-h-14.5 cursor-pointer items-center gap-3 rounded-xl border px-3.5 py-2 leading-snug transition-colors hover:bg-accent'

/** One of a few big choices. Give every tile in the group the same `name`. */
export const ChoiceTile = ({ icon, title, subtitle, ...input }: Props) => {
  return (
    <label
      className={`${tile} has-checked:border-primary has-checked:bg-accent has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring`}
    >
      <input type="radio" className="peer sr-only" {...input} />
      {icon ?? (
        <span
          className="size-4.5 shrink-0 rounded-full border-[1.5px] border-muted-foreground peer-checked:border-6 peer-checked:border-primary"
          aria-hidden
        />
      )}
      <span className="min-w-0">
        <span className="block font-semibold break-words">{title}</span>
        {subtitle && <span className="block text-sm text-muted-foreground">{subtitle}</span>}
      </span>
    </label>
  )
}
