import { useId, type ReactNode } from 'react'

type Props = {
  title: string
  /** Next to the title, or under it on a phone */
  action?: ReactNode
  children: ReactNode
  /** Its name in the demo's tour, which highlights it */
  tour?: string
}

export const Panel = ({ title, action, children, tour }: Props) => {
  const titleId = useId()
  return (
    <section
      data-tour={tour}
      className="grid grid-cols-1 content-start gap-2.5 rounded-xl bg-card px-4 py-4.5 desktop:px-6 desktop:py-5.5"
      aria-labelledby={titleId}
    >
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2.5">
        <h2 id={titleId} className="text-lg font-semibold">
          {title}
        </h2>
        {action}
      </div>
      {children}
    </section>
  )
}
