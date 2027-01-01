import { useEffect, type ReactNode } from 'react'
import { useLocation, type To } from 'react-router'
import { nameStop, useSaid } from '@/lib/trail'
import { BackBar } from './BackBar'
import { FactCells, type FactCell } from './FactCells'

type Props = {
  title: string
  subtitle?: ReactNode
  /** The section's tabs, above the title */
  tabs?: ReactNode
  /** The page one step up, instead of tabs */
  back?: { to: To; text: string }
  /** Buttons next to the title */
  actions?: ReactNode
  /** A picture before the title, such as a person's */
  picture?: ReactNode
  /** A few numbers under the title */
  facts?: FactCell[]
  /** A page under tabs has a smaller title than one by itself */
  small?: boolean
  children: ReactNode
}

/** What was just done somewhere else, such as deleting an account, said once on the page it led to. */
export const Confirmation = () => {
  const said = useSaid()
  const { state } = useLocation()
  const confirmation = said ?? (state as { confirmation?: string } | null)?.confirmation
  return confirmation && <output className="block border-b bg-secondary px-4 py-3 font-medium desktop:px-7">{confirmation}</output>
}

/** The browser tab's title, which is also what the way back to this page is called */
export const PageTitle = ({ children }: { children: string }) => {
  const { key } = useLocation()
  useEffect(() => nameStop(key, children), [key, children])
  return <title>{`${children} | TrackOwn`}</title>
}

/** The heading and the browser tab's title. Under it, the page goes from edge to edge in rows of `cells`. */
export const Page = ({ title, subtitle, tabs, back, actions, picture, facts, small = Boolean(tabs), children }: Props) => (
  <>
    <PageTitle>{title}</PageTitle>
    {back ? <BackBar {...back} /> : tabs}
    <header className="border-b bg-sky">
      <div className="flex flex-wrap items-center justify-between gap-x-5 gap-y-3.5 px-4 py-3.5 desktop:px-7 desktop:pt-6.5 desktop:pb-6">
        <div className={`flex min-w-0 gap-3.5 desktop:gap-5.5 ${picture ? 'items-start desktop:items-center' : 'items-center'}`}>
          {picture}
          <div className="min-w-0">
            <h1
              className={`font-medium tracking-tight break-words ${small ? 'text-2xl desktop:text-[1.7rem]' : 'text-[1.75rem] leading-tight desktop:text-3xl'}`}
            >
              {title}
            </h1>
            {subtitle && <div className="mt-0.5 break-words text-soft">{subtitle}</div>}
          </div>
        </div>
        {actions && <div className="flex max-w-full flex-wrap items-center gap-2.5 desktop:gap-3">{actions}</div>}
      </div>
      {facts && <FactCells facts={facts} />}
    </header>
    <Confirmation />
    {children}
  </>
)
