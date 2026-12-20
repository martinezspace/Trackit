import { ChevronLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link, useLocation } from 'react-router'

type Props = {
  title: string
  subtitle?: string
  /** The page one step up */
  back?: { to: string; text: string }
  /** Buttons next to the title */
  actions?: ReactNode
  /** A picture before the title, such as a person's */
  picture?: ReactNode
  children: ReactNode
}

/** The heading, the browser tab's title and the space around a page. */
export const Page = ({ title, subtitle, back, actions, picture, children }: Props) => {
  // What was just done somewhere else, such as deleting an account, said once on the page it led to
  const confirmation = (useLocation().state as { confirmation?: string } | null)?.confirmation
  return (
    <div className="grid max-w-[1560px] grid-cols-1 gap-3.5 p-4 desktop:gap-5 desktop:px-9 desktop:py-7">
      <title>{`${title} | TrackIt`}</title>
      {back && (
        <Link className="-mb-2 inline-flex min-h-11 items-center gap-1 justify-self-start font-semibold text-primary hover:underline" to={back.to}>
          <ChevronLeft size={17} aria-hidden />
          {back.text}
        </Link>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex min-w-0 items-center gap-4">
          {picture}
          <div className="min-w-0">
            <h1 className="text-2xl font-medium tracking-tight desktop:text-3xl">{title}</h1>
            {subtitle && <p className="break-words text-muted-foreground">{subtitle}</p>}
          </div>
        </div>
        {actions && <div className="flex max-w-full flex-wrap gap-2.5">{actions}</div>}
      </div>
      {confirmation && (
        <output className="block rounded-xl bg-accent px-4 py-3 font-medium">{confirmation}</output>
      )}
      {children}
    </div>
  )
}
