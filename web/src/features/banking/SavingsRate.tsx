import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useBankSummary } from '@/api/banking'
import { Bars, type BarItem } from '@/components/Bars'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { firstDay, lastDay, monthsBetween, thisMonth, useBankPeriod, type BankPeriod, type Month } from '@/lib/bankPeriod'
import { useFormat } from '@/lib/format'
import { savingsChoices, totalsOf, type SavingsChoice, type Totals } from '@/lib/summary'
import { useMonthNames } from '@/lib/useMonthNames'

/**
 * The months the chart shows. They follow the calendar rather than end at the month shown, so that choosing a bar only
 * moves the highlight: a whole year or its half. Years run up to today.
 */
const shownMonths = (choice: SavingsChoice, last: Month, first: Month) => {
  if (choice === 'years') return { start: first, end: thisMonth() }
  const year = last.slice(0, 4)
  const isFirstHalf = Number(last.slice(5, 7)) <= 6
  if (choice === '6') return isFirstHalf ? { start: `${year}-01`, end: `${year}-06` } : { start: `${year}-07`, end: `${year}-12` }
  return { start: `${year}-01`, end: `${year}-12` }
}

/** What share of income was left, month by month or year by year. A bar leads to its month. */
export const SavingsRate = ({ period }: { period: BankPeriod }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { linkTo } = useBankPeriod({ onlyMonths: true })
  const { monthName } = useMonthNames()
  const [choice, setChoice] = useState<SavingsChoice>('12')
  const now = thisMonth()
  const last = period.lastMonth
  const thisOne = useBankSummary([], period.from, period.to).data
  const first = (thisOne?.firstDate ?? firstDay(last)).slice(0, 7)
  const { start, end } = shownMonths(choice, last, first)
  const summary = useBankSummary([], firstDay(start), lastDay(end < now ? end : now))
  // Years are worth comparing only when there's more than one
  const choices = savingsChoices.filter((each) => each !== 'years' || first.slice(0, 4) < now.slice(0, 4))

  const barOf = (totals: Totals, bar: Pick<BarItem, 'key' | 'name' | 'short' | 'chosen' | 'to' | 'future'>): BarItem => {
    const detail = t('banking.savingsDetail', {
      income: format.money(totals.income, 0),
      spent: format.money(totals.spent, 0),
      saved: format.money(totals.saved, 0),
    })
    const rate = totals.rate === null ? '–' : format.share(totals.rate)
    return {
      ...bar,
      // A month with almost no income would flatten the others
      value: totals.rate === null || bar.future ? null : Math.max(totals.rate, -1),
      text: (
        <>
          <span className="block font-semibold">{rate}</span>
          {detail}
        </>
      ),
      spoken: `${rate}. ${detail}`,
    }
  }

  const barsOf = (flows: Parameters<typeof totalsOf>[0]) => {
    if (choice === 'years') {
      const [from, to] = [Number(start.slice(0, 4)), Number(end.slice(0, 4))]
      return Array.from({ length: to - from + 1 }, (_, index) => String(from + index)).map((year) =>
        barOf(totalsOf(flows, (month) => month.startsWith(year)), { key: year, name: year, short: year, chosen: last.startsWith(year) }),
      )
    }
    return monthsBetween(start, end).map((month) =>
      barOf(totalsOf(flows, (each) => each === month), {
        key: month,
        name: format.monthAndYear(firstDay(month)),
        short: format.month(firstDay(month)),
        chosen: month === last,
        to: linkTo({ month }),
        future: month > now,
      }),
    )
  }

  const year = last.slice(0, 4)
  const averageOf =
    choice === 'years'
      ? t('banking.averageSince', { year: start.slice(0, 4) })
      : choice === '6'
        ? t('banking.averageHalf')
        : year === now.slice(0, 4)
          ? t('banking.averageThisYear')
          : t('banking.averageIn', { year })

  return (
    <Panel
      title={t('banking.savingsRate')}
      action={
        <SegmentedControl
          label={t('banking.savingsMonths')}
          options={choices.map((value) => ({
            value,
            text: value === 'years' ? t('banking.years') : t('banking.months', { count: Number(value) }),
          }))}
          value={choice}
          onChange={setChoice}
        />
      }
    >
      <QueryState query={summary}>
        {({ flows }) => {
          const shown = thisOne && totalsOf(thisOne.flows).rate
          const average = totalsOf(flows).rate
          return (
            <>
              <div className="flex flex-wrap gap-x-9 gap-y-2">
                <Rate rate={shown ?? null} name={last === now ? t('banking.soFar', { month: monthName(last) }) : monthName(last)} />
                <Rate rate={average} name={averageOf} />
              </div>
              <Bars label={t('banking.savingsRate')} bars={barsOf(flows)} scale={(value) => format.percent(value)} />
            </>
          )
        }}
      </QueryState>
    </Panel>
  )
}

const Rate = ({ rate, name }: { rate: number | null; name: string }) => {
  const format = useFormat()
  return (
    <p>
      <span className="figure-mid block">{rate === null ? '–' : format.share(rate)}</span>
      <span className="block text-sm text-muted-foreground first-letter:uppercase">{name}</span>
    </p>
  )
}

