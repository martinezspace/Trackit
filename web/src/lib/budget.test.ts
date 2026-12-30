import { expect, test } from 'vitest'
import { daysLeft, inOrder, statusOf } from './budget'

const row = (limit: number | null, spent: number | null, usuallyLeft: number | null) => ({ limit, spent, usuallyLeft })

test('a limit is over only once more than all of it is spent', () => {
  expect(statusOf(row(100, 100.01, 0))).toBe('over')
  expect(statusOf(row(100, 100, 0))).toBe('fine')
  expect(statusOf(row(0, 1, null))).toBe('over')
  expect(statusOf(row(0, 0, 20))).toBe('fine')
})

test('rent that took all of its limit on the first day is fine, because nothing more comes', () => {
  expect(statusOf(row(2500, 2500, 0))).toBe('fine')
  expect(statusOf(row(2500, 2500, null))).toBe('close')
})

test('it warns when the rest of the period would go over as usual, but not before half of it is spent', () => {
  expect(statusOf(row(100, 60, 50))).toBe('heading')
  expect(statusOf(row(100, 60, 40))).toBe('fine')
  // A limit below what is usual would warn from the first day
  expect(statusOf(row(100, 20, 150))).toBe('fine')
})

test('without anything to compare with, four fifths is close', () => {
  expect(statusOf(row(100, 79, null))).toBe('fine')
  expect(statusOf(row(100, 80, null))).toBe('close')
  expect(statusOf(row(100, 80, 5))).toBe('close')
})

test('a missing exchange rate is unknown, not fine', () => {
  expect(statusOf(row(null, 5, 5))).toBe('unknown')
  expect(statusOf(row(5, null, 5))).toBe('unknown')
})

test('what needs attention comes first', () => {
  const named = (key: string, ...numbers: Parameters<typeof row>) => ({ key, code: null, name: key, ...row(...numbers) })
  const rows = [named('fine', 100, 10, 0), named('unknown', null, 1, 0), named('close', 100, 90, 5), named('over', 100, 120, 0), named('half', 100, 50, 0)]

  expect(inOrder(rows).map(({ key }) => key)).toEqual(['over', 'close', 'half', 'fine', 'unknown'])
})

test('today counts as a day that is left', () => {
  expect(daysLeft('2026-12-31', '2026-12-31')).toBe(1)
  expect(daysLeft('2026-12-31', '2026-12-01')).toBe(31)
  expect(daysLeft('2026-12-31', '2027-01-01')).toBe(0)
})
