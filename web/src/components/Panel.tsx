import type { ReactNode } from 'react'

export const Panel = ({ title, children }: { title: string; children: ReactNode }) => {
  return (
    <section className="grid gap-2.5 rounded-xl bg-card px-4 py-4.5 desktop:px-6 desktop:py-5.5">
      <h2 className="text-lg font-semibold">{title}</h2>
      {children}
    </section>
  )
}
