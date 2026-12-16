import type { ReactNode } from 'react'

/** The heading, the browser tab's title and the space around a page. */
export function Page({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="grid max-w-[1560px] gap-3.5 p-4 desktop:gap-5 desktop:px-9 desktop:py-7">
      <title>{`${title} | TrackIt`}</title>
      <h1 className="text-2xl font-medium tracking-tight desktop:text-3xl">{title}</h1>
      {children}
    </div>
  )
}
