import type { ReactNode } from 'react'

type Props = { name: string; total?: ReactNode; children: ReactNode }

/** What happened on one day, under the day's name. */
export const DayGroup = ({ name, total, children }: Props) => (
  <section aria-label={name}>
    <div className="flex h-10 items-end justify-between gap-4 border-b pb-1.5 text-sm text-muted-foreground">
      <h3 className="font-semibold first-letter:uppercase">{name}</h3>
      {total !== undefined && <span>{total}</span>}
    </div>
    <ul className="divide-y">{children}</ul>
  </section>
)
