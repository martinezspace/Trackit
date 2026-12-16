import type { ComponentProps, ReactNode } from 'react'

type Props = Omit<ComponentProps<'input'>, 'type'> & {
  icon: ReactNode
  title: string
  subtitle?: string
}

export const tile =
  'flex min-h-16 cursor-pointer items-center gap-3 rounded-xl border px-3.5 py-2.5 transition-colors hover:bg-accent'

/** One of a few big choices. Give every tile in the group the same `name`. */
export const ChoiceTile = ({ icon, title, subtitle, ...input }: Props) => {
  return (
    <label
      className={`${tile} has-checked:border-primary has-checked:ring-1 has-checked:ring-primary has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring`}
    >
      <input type="radio" className="sr-only" {...input} />
      {icon}
      <span className="min-w-0">
        <span className="block font-semibold break-words">{title}</span>
        {subtitle && <span className="block text-sm text-muted-foreground">{subtitle}</span>}
      </span>
    </label>
  )
}
