import { useTranslation } from 'react-i18next'
import { useXAxisScale, useYAxisScale, ZIndexLayer } from 'recharts'
import type { InstrumentPosition, Transaction } from '@/api/instruments'
import { ChartFact } from '@/components/chartParts'
import { TimeChart, type Point } from '@/components/TimeChart'
import { toneOf, toNumber, useFormat } from '@/lib/format'
import { kindColour } from '@/lib/transactions'
import { marksFor } from './marks'

type Props = {
  name: string
  days: InstrumentPosition['days']
  currency: string
  /** Shown as marks, the newest first */
  transactions: Transaction[]
  /** The transaction under the mouse, here or in the list */
  highlighted?: string
  onHighlight: (id?: string) => void
  onOpen: (id: string) => void
}

/** The price over time with the user's trades and dividends on it, and what their shares cost on average. */
export const PriceChart = ({ name, days, currency, ...marks }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const points = days.map(({ date, price, averagePrice }) => ({
    date,
    main: toNumber(price),
    second: toNumber(averagePrice),
  }))

  const describe = ({ main, second }: Point) => {
    const difference = main === null || second === null || second === 0 ? null : (main / second - 1) * 100
    return (
      <>
        <ChartFact name={t('instruments.price')} kind="main">
          {main === null ? '–' : format.price(main, currency)}
        </ChartFact>
        {second !== null && (
          <>
            <ChartFact name={t('instruments.averagePaid')} kind="second">
              {format.price(second, currency)}
            </ChartFact>
            <ChartFact name={t('instruments.difference')} tone={toneOf(difference)}>
              {format.percentChange(difference)}
            </ChartFact>
          </>
        )}
      </>
    )
  }

  return (
    <TimeChart
      label={t('instruments.chart', { name })}
      className="h-52 desktop:h-75"
      points={points}
      formatAmount={format.axisPrice}
      describe={describe}
    >
      <Marks points={points} {...marks} />
    </TimeChart>
  )
}

const radius = 5
// How far from the line a second mark of the same day is
const apart = 14

type MarksProps = Omit<Props, 'name' | 'days' | 'currency'> & { points: Point[] }

/** A ring on the line for each day with trades or dividends, in the colour of its kind. */
const Marks = ({ points, transactions, highlighted, onHighlight, onOpen }: MarksProps) => {
  const x = useXAxisScale()
  const y = useYAxisScale()
  if (!x || !y) return null

  const prices = new Map(points.map(({ date, main }) => [date, main]))
  const marks = marksFor(transactions).flatMap((mark) => {
    const price = prices.get(mark.date)
    // A mark on the first day stays inside the chart
    return price == null ? [] : [{ ...mark, left: Math.max(x(mark.date)!, radius + 2), top: y(price)! - mark.position * apart }]
  })

  return (
    <ZIndexLayer zIndex={1500}>
      {marks.map(({ key, kind, left, top, transactions }) => {
        const newest = transactions[0]!.id
        const lit = transactions.some(({ id }) => id === highlighted)
        return (
          <g
            key={key}
            className="cursor-pointer"
            onPointerEnter={() => onHighlight(newest)}
            onPointerLeave={() => onHighlight()}
            onClick={() => onOpen(newest)}
          >
            {/* Bigger than what's seen, so that it's easy to point at. It never moves, or the click would get lost. */}
            <circle cx={left} cy={top} r={12} fill="transparent" />
            <circle
              cx={left}
              cy={top}
              r={lit ? radius + 2 : radius}
              fill={lit ? kindColour[kind] : 'var(--background)'}
              stroke={kindColour[kind]}
              strokeWidth={2.25}
            />
          </g>
        )
      })}
    </ZIndexLayer>
  )
}
