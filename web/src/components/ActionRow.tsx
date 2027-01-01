import type { ReactNode } from 'react'

type Props = {
  title: string
  hint: ReactNode
  /** The button that does it */
  action: ReactNode
  /** What it asks for or says once the button was pressed */
  children?: ReactNode
}

/** Something else that can be done in a window, apart from its main button. */
export const ActionRow = ({ title, hint, action, children }: Props) => (
  <section className="grid gap-3 py-3" aria-label={title}>
    <div className="flex items-center justify-between gap-4">
      <div className="min-w-0 leading-snug">
        <h3 className="font-semibold">{title}</h3>
        <p className="mt-0.5 text-sm text-muted-foreground">{hint}</p>
      </div>
      {action}
    </div>
    {children}
  </section>
)
