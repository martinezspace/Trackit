import { useId, type ReactNode } from 'react'

type Props = {
  title: string
  /** What the name means, behind an "i" */
  hint?: ReactNode
  /** Next to the title, or under it on a phone */
  action?: ReactNode
  children: ReactNode
  /** Its name in the demo's tour, which highlights it */
  tour?: string
  className?: string
}

/** A part of a page. It has no box of its own: the lines of `cells` keep it apart from the others. */
export const Panel = ({ title, hint, action, children, tour, className = '' }: Props) => {
  const titleId = useId()
  return (
    <section
      data-tour={tour}
      className={`grid min-w-0 grid-cols-1 content-start gap-3 px-4 py-4.5 desktop:px-7 desktop:py-5 ${className}`}
      aria-labelledby={titleId}
    >
      <div className="flex min-h-8 flex-wrap items-center justify-between gap-x-4 gap-y-1">
        <h2 className="text-lg font-semibold">
          <span id={titleId}>{title}</span>
          {hint}
        </h2>
        {action}
      </div>
      {children}
    </section>
  )
}
