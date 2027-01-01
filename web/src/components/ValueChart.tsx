import { useTranslation } from 'react-i18next'
import type { Portfolio } from '@/api/portfolio'
import { TimeChart, type Point } from '@/components/TimeChart'
import { toneOf, toNumber, useFormat } from '@/lib/format'
import { ChartFact } from './chartParts'

type Props = {
  days: Portfolio['days']
  label: string
  /** What the two lines are called */
  names: { main: string; second: string }
  className?: string
}

/** The value over time, and what it would have been without earning anything. */
export const ValueChart = ({ days, label, names, className = '' }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()

  const describe = ({ main, second }: Point) => {
    const earned = main === null || second === null ? null : main - second
    return (
      <>
        <ChartFact kind="main" name={names.main}>
          {format.money(main, 0)}
        </ChartFact>
        <ChartFact kind="second" name={names.second}>
          {format.money(second, 0)}
        </ChartFact>
        <ChartFact name={t('investments.earned')} tone={toneOf(earned)}>
          {format.change(earned, 0)}
        </ChartFact>
      </>
    )
  }

  return (
    <TimeChart
      label={label}
      className={className}
      points={days.map(({ date, value, withoutEarnings }) => ({
        date,
        main: toNumber(value),
        second: toNumber(withoutEarnings),
      }))}
      formatAmount={format.short}
      describe={describe}
      shadesBetween
    />
  )
}
