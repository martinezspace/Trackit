import type { ReactNode } from 'react'
import { lowerFirst, toneOf, useFormat } from '@/lib/format'
import { ChartKeys, type ChartKey } from './chartParts'
import { FactCells, type FactCell } from './FactCells'

type Props = {
  /** What the big number is, the page's heading */
  title: ReactNode
  /** Said after the title, when that's a name. The name then stands out more. */
  about?: ReactNode
  /** Missing while it loads */
  value?: ReactNode
  /** The change under it, and anything else to say about the number */
  children?: ReactNode
  /** Which period, on the right */
  period: ReactNode
  keys?: ChartKey[]
  chart?: ReactNode
  facts?: FactCell[]
  /** Next to the chart when there's room, such as the circle */
  aside?: ReactNode
  /** Old numbers while newer ones load */
  outdated?: boolean
  tour?: string
}

/** The top of a section: the main number, its chart and the numbers behind it, with one soft light behind them all. */
export const Hero = ({ title, about, value, children, period, keys, chart, facts, aside, outdated = false, tour }: Props) => (
  <section
    className={`grid grid-cols-[minmax(0,1fr)] border-b bg-sky ${aside ? 'beside:grid-cols-[minmax(0,1fr)_25rem] wide:grid-cols-[minmax(0,1fr)_27.5rem]' : ''}`}
    data-tour={tour}
  >
    <div className="@container flex min-w-0 flex-col">
      <div className="flex flex-wrap items-start justify-between gap-x-6 gap-y-2.5 px-4 pt-4 pb-3 desktop:px-7 desktop:pt-5.5 desktop:pb-4">
        <div className={`min-w-0 transition-opacity ${outdated ? 'opacity-60' : ''}`}>
          {about ? (
            <div className="flex flex-wrap items-center gap-x-2.5 text-soft">
              <h1 className="text-lg font-semibold break-words text-foreground">{title}</h1>
              {about}
            </div>
          ) : (
            <h1 className="text-soft">{title}</h1>
          )}
          {value !== undefined && (
            <p className="figure-big text-[min(3.1rem,13.5vw)] break-words desktop:text-[3.5rem] wide:text-[3.875rem]">{value}</p>
          )}
          {children && <div className="mt-1 text-lg">{children}</div>}
        </div>
        <div className="grid max-w-full gap-1.5 desktop:gap-2.5 @[40rem]:justify-items-end">
          {period}
          {keys && <ChartKeys keys={keys} />}
        </div>
      </div>
      <div className={`mt-auto transition-opacity ${outdated ? 'opacity-60' : ''}`}>
        {chart}
        {facts && facts.length > 0 && <FactCells facts={facts} />}
      </div>
    </div>
    {aside && (
      // One under another in the column, and next to each other under the chart on a tablet
      <div className="grid min-w-0 grid-cols-[minmax(0,1fr)] content-start border-faint max-beside:border-t beside:border-l desktop:max-beside:auto-cols-fr desktop:max-beside:grid-flow-col desktop:max-beside:grid-cols-none [&>*+*]:border-faint desktop:max-beside:[&>*+*]:border-l beside:[&>*+*]:border-t max-desktop:[&>*+*]:border-t">
        {aside}
      </div>
    )}
  </section>
)

type ChangeProps = {
  /** In percent. Left out when there's nothing to compare with. */
  pct: string | number | null
  amount: string | number | null
  /** Since when */
  period: string
}

/** How much the main number changed */
export const HeroChange = ({ pct, amount, period }: ChangeProps) => {
  const format = useFormat()
  return (
    <p>
      {pct !== null && (
        <span className={`text-[1.2rem] font-semibold ${toneOf(pct)}`}>{format.percentChange(pct)}</span>
      )}{' '}
      {format.change(amount)} <span className="text-base text-soft">{lowerFirst(period)}</span>
    </p>
  )
}
