import { useTranslation } from 'react-i18next'
import { useXAxisScale, useYAxisScale, ZIndexLayer } from 'recharts'
import { toneOf, useFormat } from '@/lib/format'
import type { PriceDay } from '@/lib/prices'
import { ChartFact } from './chartParts'
import { TimeChart } from './TimeChart'

type Props = {
  name: string
  days: PriceDay[]
  formatPrice: (price: string | number) => string
  /** The day of a trade, circled on the line */
  trade?: { date: string; price: string; colour: string }
}

/** What a share cost over time */
export const SharePriceChart = ({ name, days, formatPrice, trade }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const first = Number(days[0]?.price)
  return (
    <TimeChart
      label={t('prices.chart', { name })}
      className="h-56 desktop:h-70"
      points={days.map(({ date, price }) => ({ date, main: Number(price), second: null }))}
      mostDays={6}
      formatAmount={format.axisPrice}
      describe={({ main }) => {
        const change = main === null || !first ? null : (main / first - 1) * 100
        return (
          <>
            <ChartFact kind="main" name={t('instruments.price')}>
              {main === null ? '–' : formatPrice(main)}
            </ChartFact>
            <ChartFact name={t('prices.sinceStart')} tone={toneOf(change)}>
              {format.percentChange(change)}
            </ChartFact>
          </>
        )
      }}
    >
      {trade && <TradeMark {...trade} />}
    </TimeChart>
  )
}

const TradeMark = ({ date, price, colour }: NonNullable<Props['trade']>) => {
  const left = useXAxisScale()?.(date)
  const top = useYAxisScale()?.(Number(price))
  if (left === undefined || top === undefined) return null
  return (
    <ZIndexLayer zIndex={1500}>
      {/* Never in the way of the day under the mouse */}
      <g className="pointer-events-none">
        <circle cx={Math.max(left, 8)} cy={top} r={12} fill={colour} fillOpacity={0.18} />
        <circle cx={Math.max(left, 8)} cy={top} r={6} fill="var(--background)" stroke={colour} strokeWidth={2.5} />
      </g>
    </ZIndexLayer>
  )
}
