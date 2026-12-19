import { useTranslation } from 'react-i18next'
import type { Portfolio } from '@/api/portfolio'
import { TimeChart, type Point } from '@/components/TimeChart'
import { toneOf, toNumber, useFormat } from '@/lib/format'

/** The value over time, and what it would have been without earning anything. */
export const ValueChart = ({ days, label }: { days: Portfolio['days']; label: string }) => {
  const { t } = useTranslation()
  const format = useFormat()

  const describe = ({ main, second }: Point) => {
    const earned = main === null || second === null ? null : main - second
    return (
      <>
        <dt>{t('investments.value')}</dt>
        <dd>{format.money(main, 0)}</dd>
        <dt>{t('investments.withoutEarnings')}</dt>
        <dd>{format.money(second, 0)}</dd>
        <dt>{t('investments.earned')}</dt>
        <dd className={toneOf(earned)}>{format.change(earned, 0)}</dd>
      </>
    )
  }

  return (
    <TimeChart
      label={label}
      className="h-60 desktop:h-72.5"
      points={days.map(({ date, value, withoutEarnings }) => ({
        date,
        main: toNumber(value),
        second: toNumber(withoutEarnings),
      }))}
      formatAmount={format.short}
      describe={describe}
    />
  )
}
