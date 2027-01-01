import { addMonths, differenceInCalendarDays, format, parseISO, startOfMonth, subMonths } from 'date-fns'
import type { SummaryFlow } from '@/api/banking'
import type { Goal } from '@/api/goals'
import { toNumber } from './format'
import { knownMonths, usualSpending } from './howLong'
import { toDay } from './period'
import { totalsOf } from './savings'

const daysInMonth = 365.25 / 12
const fewestMonths = 3
// Beyond this it's the same answer
const mostYears = 50

/** The days goals are measured over: a year back from today, and from the start of that month for full months */
export const lastYear = (today = new Date()) => {
  const from = subMonths(today, 12)
  return { from: toDay(from), firstMonth: toDay(startOfMonth(from)), to: toDay(today) }
}

export type GoalProgress = {
  saved: number | null
  /** Null when it isn't known, as for an emergency fund before there's enough history */
  target: number | null
  /** From 0 to 1, or null when either isn't known */
  share: number | null
  reached: boolean
  /** The account it was in is gone, so another one has to be chosen */
  accountGone: boolean
}

type Balance = { id: string; balance: number | null }

/** What a goal's progress is worked out from. Something still loading is undefined. */
export type Money = {
  /** In the main currency, today */
  accounts: Balance[]
  netWorth: number | null
  /** Of the last year and the current month */
  summary: { flows: SummaryFlow[]; firstDate: string | null } | undefined
}

/** How much is put aside for it, in its account or as typed in */
const putAside = ({ accountId, saved }: Goal, accounts: Balance[]) => {
  if (accountId === null) return { saved: toNumber(saved), accountGone: saved === null }
  const account = accounts.find(({ id }) => id === accountId)
  return { saved: account?.balance ?? null, accountGone: !account }
}

export const progressOf = (goal: Goal, { accounts, netWorth, summary }: Money, today = new Date()): GoalProgress => {
  const of = (saved: number | null, target: number | null, accountGone = false): GoalProgress => ({
    saved,
    target,
    share: saved === null || target === null || target <= 0 ? null : Math.min(1, Math.max(0, saved / target)),
    reached: saved !== null && target !== null && saved >= target,
    accountGone,
  })
  const target = toNumber(goal.target)
  switch (goal.kind) {
    case 'NAMED': {
      const { saved, accountGone } = putAside(goal, accounts)
      return of(saved, target, accountGone)
    }
    case 'EMERGENCY_FUND': {
      const { saved, accountGone } = putAside(goal, accounts)
      const usual = summary && usualSpending(summary, today)
      return of(saved, usual ? usual.monthly * goal.months! : null, accountGone)
    }
    case 'MONTHLY_SAVINGS': {
      const month = format(today, 'yyyy-MM')
      return of(summary ? totalsOf(summary.flows, (each) => each === month).saved : null, target)
    }
    case 'NET_WORTH':
      return of(netWorth, target)
  }
}

/** How much to put aside each month to have it all by its day. Null without a day, or once it has come. */
export const neededMonthly = ({ dueOn }: Goal, { saved, target }: GoalProgress, today = new Date()) => {
  if (!dueOn || saved === null || target === null) return null
  const days = differenceInCalendarDays(parseISO(dueOn), today)
  if (days <= 0) return null
  // In the last month there's no other month to split it over
  return Math.max(0, target - saved) / Math.max(1, days / daysInMonth)
}

/** In how many of the last full months enough was saved */
export const monthsReached = (target: number, summary: { flows: SummaryFlow[]; firstDate: string | null }, today = new Date()) => {
  const months = knownMonths(summary, today)
  const enough = months.filter((month) => (totalsOf(summary.flows, (each) => each === month).saved ?? -Infinity) >= target)
  return { reached: enough.length, of: months.length }
}

type Day = { date: string; value: string | null }

/**
 * How much net worth grew a month, over the days given. It starts at the first day with anything, because before that
 * TrackOwn didn't know of it. Null when that's under three months.
 */
export const monthlyGrowth = (days: Day[]) => {
  const first = days.find(({ value }) => value !== null && Number(value) !== 0)
  const last = days.at(-1)
  if (!first || !last || last.value === null) return null
  const months = differenceInCalendarDays(parseISO(last.date), parseISO(first.date)) / daysInMonth
  // A few days short of three months is still three months
  return Math.round(months) < fewestMonths ? null : (Number(last.value) - Number(first.value)) / months
}

/** The month a target is reached at a steady pace: yyyy-MM-dd, "never" when it isn't getting closer, or "far". */
export const reachedAround = (missing: number, monthly: number, today = new Date()): string | 'never' | 'far' => {
  if (monthly <= 0) return 'never'
  const months = missing / monthly
  return months > mostYears * 12 ? 'far' : toDay(addMonths(today, Math.ceil(months)))
}
