import { expect, test } from 'vitest'
import { datesOf, readPeriod, writePeriod } from './period'

const monday = new Date(2026, 2, 16)

test('the address is read into a period, and anything else becomes this year', () => {
  expect(readPeriod('3M')).toBe('3M')
  expect(readPeriod('2026-01-01_2026-02-01')).toEqual({ from: '2026-01-01', to: '2026-02-01' })
  for (const wrong of [null, '', '2W', '2026-02-01_2026-01-01', '2026-02-01_2026-02-01', '2026-13-01_2026-14-01']) {
    expect(readPeriod(wrong)).toBe('YTD')
  }
})

test('a written period reads back the same', () => {
  expect(writePeriod('YTD')).toBeUndefined()
  expect(readPeriod(writePeriod('1Y')!)).toBe('1Y')
  expect(writePeriod({ from: '2026-01-01', to: '2026-02-01' })).toBe('2026-01-01_2026-02-01')
})

test('one day is compared with the previous workday', () => {
  expect(datesOf('1D', monday)).toEqual({ from: '2026-03-13' })
})

test('this year is compared with the last day of the previous one', () => {
  expect(datesOf('YTD', monday)).toEqual({ from: '2025-12-31' })
})

test('everything has no first day', () => {
  expect(datesOf('ALL', monday)).toEqual({})
})
