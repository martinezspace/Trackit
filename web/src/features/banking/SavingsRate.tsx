import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useBankSummary } from '@/api/banking'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { useFormat } from '@/lib/format'
import { addMonths, firstDay, lastDay, monthsBetween, thisMonth, useBankPeriod, type BankPeriod, type Month } from './month'
import { savingsChoices, totalsOf, type SavingsChoice, type Totals } from './summary'

type Props = {
  accountIds: string[]
  period: BankPeriod
  /** The day of the first transaction, where "All" starts */
  firstDate: string | null
}

type Bar = Totals & { key: string; name: string; short: string; link: string; current: boolean; future: boolean }

/**
 * The months the chart shows. They follow the calendar rather than end at the period shown, so that choosing a bar
 * only moves the highlight: a whole year, its half, or the year before it too. "All" and years run up to today.
 */
const shownMonths = (choice: SavingsChoice, last: Month, first: Month) => {
  if (choice === 'all' || choice === 'years') return { start: first, end: thisMonth() }
  const size = Number(choice)
  const year = last.slice(0, 4)
  const end = size === 6 && Number(last.slice(5, 7)) <= 6 ? `${year}-06` : `${year}-12`
  return { start: addMonths(end, 1 - size), end }
}

/** What share of income was left, month by month or year by year. A bar leads to its period. */
export const SavingsRate = ({ accountIds, period, firstDate }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { linkTo } = useBankPeriod()
  const [choice, setChoice] = useState<SavingsChoice>('12')
  const last = period.lastMonth
  const first = (firstDate ?? firstDay(last)).slice(0, 7)
  const { start, end } = shownMonths(choice, last, first)
  const today = thisMonth()
  const summary = useBankSummary(accountIds, firstDay(start), lastDay(end < today ? end : today))

  const bars = (flows: Parameters<typeof totalsOf>[0]): Bar[] => {
    if (choice === 'years') {
      const years = Array.from({ length: Number(end.slice(0, 4)) - Number(start.slice(0, 4)) + 1 }, (_, index) =>
        String(Number(start.slice(0, 4)) + index),
      )
      return years.map((year) => ({
        key: year,
        name: year,
        short: year,
        link: linkTo({ year: Number(year) }),
        current: period.kind === 'year' && period.from.startsWith(year),
        future: false,
        ...totalsOf(flows, (month) => month.startsWith(year)),
      }))
    }
    const many = monthsBetween(start, end).length > 12
    return monthsBetween(start, end).map((month) => ({
      key: month,
      name: format.monthAndYear(firstDay(month)),
      short: !many || month.endsWith('-01') ? format.month(firstDay(month)) : '',
      link: linkTo({ month }),
      current: period.kind === 'month' && period.lastMonth === month,
      future: month > today,
      ...totalsOf(flows, (each) => each === month),
    }))
  }

  return (
    <Panel
      title={t('banking.savingsRate')}
      action={
        <SegmentedControl
          label={t('banking.savingsMonths')}
          options={savingsChoices.map((value) => ({
            value,
            text: value === 'all' ? t('banking.all') : value === 'years' ? t('banking.years') : t('banking.months', { count: Number(value) }),
          }))}
          value={choice}
          onChange={setChoice}
        />
      }
    >
      <QueryState query={summary}>
        {({ flows }) => {
          const shown = bars(flows)
          const together = totalsOf(flows)
          return (
            <>
              {together.rate !== null && (
                <p className="-mt-1 text-sm text-muted-foreground">{t('banking.onAverage', { rate: format.share(together.rate) })}</p>
              )}
              <Bars bars={shown} average={together.rate} labels={shown.length <= 12} />
            </>
          )
        }}
      </QueryState>
    </Panel>
  )
}

const Bars = ({ bars, average, labels }: { bars: Bar[]; average: number | null; labels: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  // Losses go below the line, so the scale covers both sides
  const highest = Math.max(0.1, average ?? 0, ...bars.map(({ rate }) => rate ?? 0))
  const lowest = Math.min(0, ...bars.map(({ rate }) => Math.max(rate ?? 0, -1)))
  const span = highest - lowest
  const at = (rate: number) => ((highest - rate) / span) * 100

  return (
    <div className="relative">
      {average !== null && (
        <span
          className="pointer-events-none absolute inset-x-0 border-t border-dashed border-foreground/40"
          // The bars' area starts below the room for the labels
          style={{ top: `calc(1.25rem + (100% - 1.25rem - 1.75rem) * ${at(average) / 100})` }}
          aria-hidden
        />
      )}
      <ol className="flex h-56 items-stretch gap-0.5 pt-5 desktop:gap-1.5" aria-label={t('banking.savingsRate')}>
        {bars.map((bar) => {
          const rate = bar.rate === null ? 0 : Math.max(bar.rate, -1)
          const top = at(Math.max(rate, 0))
          const height = (Math.abs(rate) / span) * 100
          const detail = t('banking.savingsDetail', {
            income: format.money(bar.income, 0),
            spent: format.money(bar.spent, 0),
            saved: format.money(bar.saved, 0),
          })
          // Nothing to show or open yet, only its place in the year
          if (bar.future) {
            return (
              <li key={bar.key} className="grid min-w-0 flex-1 grid-rows-[1fr_1.75rem]" aria-hidden>
                <span />
                <span className="truncate pt-1.5 text-center text-xs text-muted-foreground/60 first-letter:uppercase">{bar.short}</span>
              </li>
            )
          }
          return (
            <li key={bar.key} className="group relative min-w-0 flex-1">
              <Link
                to={bar.link}
                preventScrollReset
                aria-current={bar.current ? 'true' : undefined}
                aria-label={`${bar.name}: ${bar.rate === null ? '–' : format.share(bar.rate)}. ${detail}`}
                className="grid h-full grid-rows-[1fr_1.75rem] rounded-md hover:bg-accent/60"
              >
                <span className="relative block" aria-hidden>
                  <span
                    className={`absolute inset-x-[14%] rounded-[4px] ${
                      rate < 0 ? 'bg-loss/70' : bar.current ? 'bg-primary' : 'bg-foreground/25 group-hover:bg-foreground/40'
                    }`}
                    style={{ top: `${top}%`, height: `max(${height}%, 2px)` }}
                  />
                  {labels && bar.rate !== null && (
                    <span
                      className="absolute inset-x-0 -translate-y-full pb-0.5 text-center text-xs font-semibold text-muted-foreground tabular-nums"
                      style={{ top: `${top}%` }}
                    >
                      {Math.round(bar.rate * 100)}%
                    </span>
                  )}
                </span>
                <span
                  className={`truncate pt-1.5 text-center text-xs first-letter:uppercase ${bar.current ? 'font-semibold' : 'text-muted-foreground'}`}
                  aria-hidden
                >
                  {bar.short}
                </span>
              </Link>
              <span
                role="presentation"
                className="pointer-events-none absolute bottom-full left-1/2 z-10 mb-1 hidden w-max -translate-x-1/2 rounded-lg bg-popover px-3 py-2 text-sm shadow-md group-hover:block group-focus-within:block"
              >
                <span className="block font-semibold first-letter:uppercase">{bar.name}</span>
                {detail}
              </span>
            </li>
          )
        })}
      </ol>
    </div>
  )
}
