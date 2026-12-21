import { useSearchParams } from 'react-router'

/** yyyy-MM */
export type Month = string

export const thisMonth = (): Month => new Date().toLocaleDateString('sv').slice(0, 7)

const today = () => new Date().toLocaleDateString('sv')

export const addMonths = (month: Month, count: number): Month => {
  const [year, number] = month.split('-').map(Number)
  return new Date(Date.UTC(year!, number! - 1 + count, 1)).toISOString().slice(0, 7)
}

export const firstDay = (month: Month) => `${month}-01`

export const lastDay = (month: Month) => {
  const [year, number] = month.split('-').map(Number)
  return new Date(Date.UTC(year!, number!, 0)).toISOString().slice(0, 10)
}

/** Today and yesterday, as yyyy-MM-dd */
export const recentDays = () => ({
  today: today(),
  yesterday: new Date(Date.now() - 86_400_000).toLocaleDateString('sv'),
})

/** Things that happened, grouped by their day, in the order given */
export const byDay = <Item>(items: Item[], dayOf: (item: Item) => string) => {
  const days = new Map<string, Item[]>()
  for (const item of items) days.set(dayOf(item), [...(days.get(dayOf(item)) ?? []), item])
  return [...days.entries()]
}

const addDays = (day: string, count: number) => {
  const date = new Date(`${day}T00:00:00Z`)
  date.setUTCDate(date.getUTCDate() + count)
  return date.toISOString().slice(0, 10)
}

const daysBetween = (from: string, to: string) =>
  Math.round((Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / 86_400_000)

/** The months from one to another, both included */
export const monthsBetween = (from: Month, to: Month): Month[] => {
  const months: Month[] = []
  for (let month = from; month <= to; month = addMonths(month, 1)) months.push(month)
  return months
}

export type Kind = 'month' | 'year' | 'range'

export type BankPeriod = {
  kind: Kind
  from: string
  to: string
  /** The same length just before, to compare with */
  before: { from: string; to: string }
  /** The month the savings rate leads up to */
  lastMonth: Month
}

const monthPeriod = (month: Month): BankPeriod => ({
  kind: 'month',
  from: firstDay(month),
  to: lastDay(month),
  before: { from: firstDay(addMonths(month, -1)), to: lastDay(addMonths(month, -1)) },
  lastMonth: month,
})

const yearPeriod = (year: number): BankPeriod => ({
  kind: 'year',
  from: `${year}-01-01`,
  to: `${year}-12-31`,
  before: { from: `${year - 1}-01-01`, to: `${year - 1}-12-31` },
  lastMonth: String(year) === thisMonth().slice(0, 4) ? thisMonth() : `${year}-12`,
})

const rangePeriod = (from: string, to: string): BankPeriod => {
  const length = daysBetween(from, to)
  return {
    kind: 'range',
    from,
    to,
    before: { from: addDays(from, -length - 1), to: addDays(from, -1) },
    lastMonth: to.slice(0, 7) > thisMonth() ? thisMonth() : to.slice(0, 7),
  }
}

const isDay = (value: string | null): value is string => Boolean(value && /^\d{4}-\d{2}-\d{2}$/.test(value))

/**
 * The period Banking shows, from the page's address: a month (month=2026-12), a year (year=2026) or two days
 * (from=…&to=…). The current month without a choice, and never one that hasn't started.
 */
export const useBankPeriod = () => {
  const [search] = useSearchParams()
  const current = thisMonth()
  const month = search.get('month')
  const year = Number(search.get('year'))
  const from = search.get('from')
  const to = search.get('to')

  const period: BankPeriod =
    isDay(from) && isDay(to) && from <= to && from <= today()
      ? rangePeriod(from, to)
      : year >= 1990 && year <= Number(current.slice(0, 4))
        ? yearPeriod(year)
        : monthPeriod(month && /^\d{4}-\d{2}$/.test(month) && month <= current ? month : current)

  /** The same address with another period. The current month needs nothing in it. */
  const linkTo = (next: { month?: Month; year?: number; from?: string; to?: string }) => {
    const params = new URLSearchParams(search)
    for (const part of ['month', 'year', 'from', 'to']) params.delete(part)
    if (next.month && next.month !== current) params.set('month', next.month)
    if (next.year) params.set('year', String(next.year))
    if (next.from && next.to) {
      params.set('from', next.from)
      params.set('to', next.to)
    }
    const query = params.toString().replaceAll('%2C', ',')
    return query ? `/banking?${query}` : '/banking'
  }

  /** The period one step earlier or later, or none when it would start after today or isn't a month or year */
  const step = (count: number) => {
    if (period.kind === 'month') {
      const next = addMonths(period.lastMonth, count)
      return next <= current ? linkTo({ month: next }) : undefined
    }
    if (period.kind === 'year') {
      const next = Number(period.from.slice(0, 4)) + count
      return next <= Number(current.slice(0, 4)) ? linkTo({ year: next }) : undefined
    }
    return undefined
  }

  return { period, current, linkTo, step }
}
