import { expect, test } from 'vitest'
import { createFormat, toneOf } from './format'

const english = createFormat('en', false)
const polish = createFormat('pl', false)
// Intl puts spaces that don't break between digits
const plain = (text: string) => text.replace(/\s/g, ' ')

test('amounts follow the language', () => {
  expect(english.money('1234.5')).toBe('1,234.50')
  expect(plain(polish.money('1234.5'))).toBe('1 234,50')
})

test('changes have a sign, except for zero', () => {
  expect(english.change('5')).toBe('+5.00')
  expect(english.change('-5')).toBe('−5.00')
  expect(english.change('0.00')).toBe('0.00')
  expect(english.percentChange('-12.34')).toBe('−12.3%')
})

test('an unknown amount is a dash, also when amounts are hidden', () => {
  expect(english.money(null)).toBe('–')
  expect(createFormat('en', true).money(null)).toBe('–')
  expect(createFormat('en', true).money('5')).toBe('••••')
})

// The app is replaced a moment after the services, and can be newer than them on your own machine
test("an amount the backend doesn't send yet is a dash too, never NaN", () => {
  const missing = undefined as unknown as null
  expect(english.percentChange(missing)).toBe('–')
  expect(english.money(missing)).toBe('–')
  expect(toneOf(missing)).toBe('text-muted-foreground')
})

test('a day stays the same day in every time zone', () => {
  expect(english.date('2026-03-05')).toBe('5 Mar 2026')
  expect(polish.date('2026-03-05')).toBe('5 mar 2026')
})
