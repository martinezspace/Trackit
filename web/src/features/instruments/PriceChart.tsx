import { useTranslation } from 'react-i18next'
import { useChartHeight, useChartWidth, useXAxisScale, useYAxisScale, ZIndexLayer } from 'recharts'
import type { InstrumentPosition, Transaction } from '@/api/instruments'
import { TimeChart, type Point } from '@/components/TimeChart'
import { toneOf, toNumber, useFormat } from '@/lib/format'
import { useIsDesktop } from '@/lib/useIsDesktop'
import { marksFor, type Mark } from './marks'
import { kindColour } from '@/lib/transactions'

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
        <dt>{t('instruments.price')}</dt>
        <dd>{main === null ? '–' : format.price(main, currency)}</dd>
        {second !== null && (
          <>
            <dt>{t('instruments.yourAverage')}</dt>
            <dd>{format.price(second, currency)}</dd>
            <dt>{t('instruments.difference')}</dt>
            <dd className={toneOf(difference)}>{format.percentChange(difference)}</dd>
          </>
        )}
      </>
    )
  }

  return (
    <TimeChart
      label={t('instruments.chart', { name })}
      className="h-65 desktop:h-82.5"
      points={points}
      formatAmount={format.axisPrice}
      describe={describe}
    >
      <Ground points={points} />
      <Marks points={points} {...marks} />
    </TimeChart>
  )
}

/** Fills everything under the price, so that the line is where the sky ends. */
const Ground = ({ points }: { points: Point[] }) => {
  const x = useXAxisScale()
  const y = useYAxisScale()
  const width = useChartWidth()
  const height = useChartHeight()
  const known = points.filter(({ main }) => main !== null)
  if (!x || !y || !width || !height || known.length === 0) return null

  const line = known.map(({ date, main }) => `${x(date)},${y(main)}`)
  const last = y(known[known.length - 1]!.main)
  return (
    <ZIndexLayer zIndex={-200}>
      <polygon
        className="fill-background"
        points={[`0,${height}`, `0,${y(known[0]!.main)}`, ...line, `${width},${last}`, `${width},${height}`].join(' ')}
      />
    </ZIndexLayer>
  )
}

const radius = 10
const distance = 20

type MarksProps = Omit<Props, 'name' | 'days' | 'currency'> & { points: Point[] }

const Marks = ({ points, transactions, highlighted, onHighlight, onOpen }: MarksProps) => {
  const isDesktop = useIsDesktop()
  const x = useXAxisScale()
  const y = useYAxisScale()
  if (!x || !y) return null

  const prices = new Map(points.map(({ date, main }) => [date, main]))
  const marks = marksFor(transactions)
    .flatMap((mark) => {
      const price = prices.get(mark.date)
      // A mark on the first day stays inside the chart
      return price == null ? [] : [{ ...mark, left: Math.max(x(mark.date)!, radius + 2), line: y(price)! }]
    })
    // The higher ones are drawn first, so that their line doesn't cross the letter below
    .toSorted((a, b) => b.position - a.position)
  // With many of them, letters would cover the line and each other
  const small = marks.length > (isDesktop ? 40 : 16)
  const lit = marks.find((mark) => mark.transactions.some(({ id }) => id === highlighted))

  return (
    <ZIndexLayer zIndex={1500}>
      {marks.map((mark) => {
        const newest = mark.transactions[0]!.id
        return (
          <g
            key={mark.key}
            className="cursor-pointer"
            onPointerEnter={() => onHighlight(newest)}
            onPointerLeave={() => onHighlight()}
            onClick={() => onOpen(newest)}
          >
            {small ? (
              <circle className="fill-card" cx={mark.left} cy={mark.line} r={4.5} stroke={kindColour[mark.kind]} strokeWidth={2} />
            ) : (
              <Badge mark={mark} />
            )}
          </g>
        )
      })}
      {/* Drawn over the others. The one under the mouse must not move, or the click on it gets lost. */}
      {lit && (
        <g className="pointer-events-none">
          <Badge mark={lit} lit />
        </g>
      )}
    </ZIndexLayer>
  )
}

/** A letter in a circle, next to its place on the line. */
const Badge = ({ mark, lit = false }: { mark: Mark & { left: number; line: number }; lit?: boolean }) => {
  const { t } = useTranslation()
  const { left, line, kind, position } = mark
  const top = line + (kind === 'DIVIDEND' ? 1 : -1) * (distance + position * 2.3 * radius)
  return (
    <>
      <line className="stroke-foreground/45" x1={left} y1={line} x2={left} y2={top} />
      <circle
        className={lit ? 'fill-foreground' : 'fill-card'}
        cx={left}
        cy={top}
        r={radius}
        stroke={kindColour[kind]}
        strokeWidth={2}
      />
      <text
        className={`text-[11px] font-bold ${lit ? 'fill-background' : 'fill-foreground'}`}
        x={left}
        y={top}
        dy="0.35em"
        textAnchor="middle"
      >
        {t(`instruments.letter.${kind}`)}
      </text>
    </>
  )
}
