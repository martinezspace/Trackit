import { expect, test } from 'vitest'
import type { SummaryFlow } from '@/api/banking'
import { goal } from '@/test/backend'
import { monthlyGrowth, monthsReached, neededMonthly, progressOf, reachedAround, type Money } from './goals'

const today = new Date('2026-12-20T12:00:00')

const flow = (month: string, kind: SummaryFlow['kind'], amount: string | null): SummaryFlow => ({
  month, categoryId: null, kind, direction: kind === 'INCOME' ? 'INBOUND' : 'OUTBOUND', amount, count: 1,
})

const flows = ['2026-09', '2026-10', '2026-11', '2026-12'].flatMap((month, index) => [
  flow(month, 'INCOME', String(5000 + index * 1000)),
  flow(month, 'SPENDING', '4000.00'),
])

const money: Money = {
  accounts: [{ id: 'savings', balance: 8000 }, { id: 'euro', balance: null }],
  netWorth: 250_000,
  summary: { flows, firstDate: '2026-08-15' },
}

test('what is saved is typed in, or everything in its account', () => {
  expect(progressOf(goal(), money)).toMatchObject({ saved: 3000, target: 12_000, share: 0.25, reached: false })
  expect(progressOf(goal({ accountId: 'savings', accountSource: 'BANK', saved: null }), money)).toMatchObject({ saved: 8000 })
  expect(progressOf(goal({ saved: '12000.00' }), money)).toMatchObject({ share: 1, reached: true })
})

test('an account without a balance is unknown, and one that is gone says so', () => {
  const inAccount = (accountId: string | null) => progressOf(goal({ accountId, saved: null }), money)

  expect(inAccount('euro')).toMatchObject({ saved: null, share: null, reached: false, accountGone: false })
  expect(inAccount('closed')).toMatchObject({ saved: null, accountGone: true })
  // The backend forgot it with the account
  expect(inAccount(null)).toMatchObject({ saved: null, accountGone: true })
})

test('an emergency fund follows usual spending, once three months are known', () => {
  const fund = goal({ kind: 'EMERGENCY_FUND', target: null, months: 6, saved: '6000.00' })

  expect(progressOf(fund, money, today)).toMatchObject({ target: 24_000, share: 0.25 })
  expect(progressOf(fund, { ...money, summary: { flows, firstDate: '2026-10-01' } }, today)).toMatchObject({ target: null, share: null })
})

test('monthly savings are of this month, and count in how many full months it worked', () => {
  const savings = goal({ kind: 'MONTHLY_SAVINGS', target: '2000.00', saved: null })

  expect(progressOf(savings, money, today)).toMatchObject({ saved: 4000, reached: true })
  // 1,000 in September, 2,000 in October and 3,000 in November
  expect(monthsReached(2000, money.summary!, today)).toEqual({ reached: 2, of: 3 })
})

test('spending more than came in is no progress, not a bar below zero', () => {
  const savings = goal({ kind: 'MONTHLY_SAVINGS', target: '2000.00' })
  const spent = { flows: [flow('2026-12', 'SPENDING', '100.00')], firstDate: '2026-01-01' }

  expect(progressOf(savings, { ...money, summary: spent }, today)).toMatchObject({ saved: -100, share: 0 })
})

test('what to put aside is split over the time that is left', () => {
  const needed = (dueOn: string | null) => {
    const each = goal({ dueOn })
    return neededMonthly(each, progressOf(each, money), today)
  }

  expect(needed('2027-06-20')).toBeCloseTo(9000 / (182 / (365.25 / 12)), 5)
  // Less than a month is still all of it
  expect(needed('2026-12-27')).toBe(9000)
  expect(needed('2026-12-20')).toBeNull()
  expect(needed(null)).toBeNull()
})

test('the pace starts with the first money there was, and needs three months', () => {
  const growth = (...days: [string, string | null][]) => monthlyGrowth(days.map(([date, value]) => ({ date, value })))

  expect(growth(['2026-01-01', '0'], ['2026-06-20', '1000'], ['2026-12-20', '7000'])).toBeCloseTo(6000 / (183 / (365.25 / 12)), 5)
  expect(growth(['2026-11-20', '1000'], ['2026-12-20', '7000'])).toBeNull()
  expect(growth(['2026-01-01', '5'], ['2026-12-20', null])).toBeNull()
  expect(growth()).toBeNull()
})

test('a target is reached around a month, or never at this pace', () => {
  expect(reachedAround(10_000, 1000, today)).toBe('2027-10-20')
  expect(reachedAround(10_000, 0, today)).toBe('never')
  expect(reachedAround(10_000, -5, today)).toBe('never')
  expect(reachedAround(10_000, 1, today)).toBe('far')
})
