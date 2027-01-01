import { expect, test } from 'vitest'
import { changeIn, daysFrom, periodAround, priceOn } from './prices'
import { inDays } from './period'

const days = [
  { date: '2026-12-01', price: '100' },
  { date: '2026-12-04', price: '110' },
  { date: '2026-12-07', price: '99' },
]

test('a day without trading has the price of the day before it', () => {
  expect(priceOn(days, '2026-12-06')?.date).toBe('2026-12-04')
  expect(priceOn(days, '2026-11-30')).toBeUndefined()
})

test('a period starts with the price it is compared with', () => {
  expect(daysFrom(days, '2026-12-05').map(({ date }) => date)).toEqual(['2026-12-04', '2026-12-07'])
  expect(daysFrom(days, '2026-01-01')).toEqual(days)
  expect(changeIn(daysFrom(days, '2026-12-05'))).toBeCloseTo(-10)
})

test('with one price there is no change', () => {
  expect(changeIn(days.slice(0, 1))).toBeNull()
  expect(changeIn([])).toBeNull()
})

test('the chart is long enough for the trade to be on it', () => {
  expect(periodAround()).toBe('3M')
  expect(periodAround(inDays(-10))).toBe('3M')
  expect(periodAround(inDays(-200))).toBe('1Y')
  expect(periodAround(inDays(-900))).toBe('ALL')
})
