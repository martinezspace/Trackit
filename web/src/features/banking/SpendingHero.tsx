import { lazy, Suspense, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import type { FactCell } from '@/components/FactCells'
import { Hero } from '@/components/Hero'
import { today } from '@/lib/netWorth'
import type { BankPeriod } from '@/lib/bankPeriod'
import { toNumber, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { changeOf } from '@/lib/summary'
import { useMonthNames } from '@/lib/useMonthNames'
import { usePeriodBeforeName } from '@/lib/usePeriodBeforeName'
import { PeriodChoice } from './PeriodChoice'

const SpendingChart = lazy(() => import('./SpendingChart').then(({ SpendingChart }) => ({ default: SpendingChart })))

type SpendingDays = { date: string; spent: string | null }[]

type Props = {
  /** Whose spending it is */
  together?: boolean
  period: BankPeriod
  firstYear: number
  /** Missing while it loads */
  spent: number | null | undefined
  spentBefore: number | null | undefined
  days: SpendingDays | undefined
  daysBefore: SpendingDays | undefined
  facts: FactCell[] | undefined
  /** Shown in place of the chart while the numbers load, or when they can't be read */
  loading?: ReactNode
  aside?: ReactNode
  outdated: boolean
  tour?: string
}

/** How much was spent in the period, how that compares, and how it added up day by day. */
export const SpendingHero = (props: Props) => {
  const { together = false, period, firstYear, spent, spentBefore, days, daysBefore, facts, loading, aside, outdated, tour } = props
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const { inMonth, monthName } = useMonthNames()
  const beforeName = usePeriodBeforeName(period)
  const now = today()
  const year = period.from.slice(0, 4)

  const inPeriod =
    period.kind === 'month' ? inMonth(period.lastMonth) : period.kind === 'year' ? t('banking.inYear', { year }) : t('banking.inChosen')
  const names = {
    month: { main: monthName(period.lastMonth), second: monthName(period.before.from.slice(0, 7)) },
    year: { main: year, second: period.before.from.slice(0, 4) },
    range: { main: t('banking.thisTime'), second: t('banking.timeBefore') },
  }[period.kind]
  const compared = Boolean(daysBefore?.some(({ spent: amount }) => amount !== null && Number(amount) !== 0))
  // Both lines start on the first day. A longer month before is cut to the days of this one.
  const points = days?.map(({ date, spent: amount }, index) => ({
    date,
    main: date > now ? null : toNumber(amount),
    second: compared ? toNumber(daysBefore?.[index]?.spent ?? null) : null,
  }))
  const change = spent === undefined || spentBefore === undefined ? null : changeOf(spentBefore, spent)

  return (
    <Hero
      title={[t(together ? 'banking.spentTogetherIn' : 'banking.spentIn', { inPeriod }), currency].join(', ')}
      value={spent === undefined ? undefined : format.money(spent)}
      period={<PeriodChoice firstYear={firstYear} />}
      keys={[{ kind: 'main', text: names.main }, ...(compared ? [{ kind: 'second' as const, text: names.second }] : [])]}
      chart={
        points && points.length > 1 ? (
          <Suspense fallback={<div className="h-52 desktop:h-70" />}>
            <SpendingChart
              label={t('banking.spendingChart')}
              points={points}
              names={compared ? names : { main: names.main }}
            />
          </Suspense>
        ) : (
          <div className="grid h-52 place-items-center px-4 desktop:h-70">{loading}</div>
        )
      }
      facts={facts}
      aside={aside}
      loading={spent === undefined}
      outdated={outdated}
      tour={tour}
    >
      {/* The line is there from the start, because what it's compared with comes after the number itself */}
      <p className="min-h-7.5">
        {change !== null && (
          <>
            <span className="text-[1.2rem] font-semibold">{format.percentChange(change * 100)}</span>{' '}
            <span className="text-base text-soft">{t('banking.vs', { period: beforeName })}</span>
          </>
        )}
      </p>
    </Hero>
  )
}
