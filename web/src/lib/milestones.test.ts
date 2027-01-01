import { expect, test } from 'vitest'
import { monthsInARow, passedOn, roundUnder } from './milestones'

test('round numbers come closer together for smaller amounts', () => {
  expect([900, 1700, 7300, 43_000, 97_000, 170_375, 640_000, 1_200_000].map(roundUnder)).toEqual([
    0, 1500, 7000, 40_000, 90_000, 150_000, 600_000, 1_000_000,
  ])
})

test('the day a round number was first passed is the one shown', () => {
  const days = [
    { date: '2026-01-01', value: '90000' },
    { date: '2026-02-01', value: '101000' },
    { date: '2026-02-02', value: '99000' },
    { date: '2026-03-01', value: '104000' },
  ]
  expect(passedOn(days)).toEqual({ mark: 100_000, date: '2026-02-01' })
})

test('a number that was there from the first day was not passed', () => {
  expect(passedOn([{ date: '2026-01-01', value: '101000' }, { date: '2026-01-02', value: '102000' }])).toBeUndefined()
  expect(passedOn([])).toBeUndefined()
})

test('months in a row end with the first one in which nothing was put in', () => {
  const day = (date: string, withoutEarnings: string | null) => ({ date, value: null, withoutEarnings })
  const days = [day('2026-01-05', '100'), day('2026-02-05', '100'), day('2026-03-05', '200'), day('2026-04-05', '300')]
  expect(monthsInARow(days)).toBe(2)
  // This month isn't over
  expect(monthsInARow([...days, day('2026-05-01', '300')])).toBe(2)
  expect(monthsInARow([])).toBe(0)
})
