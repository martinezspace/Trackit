import { expect, test } from 'vitest'
import { transaction } from '@/test/backend'
import { marksFor } from './marks'

test('the same kind on one day is one mark', () => {
  const marks = marksFor([
    transaction({ id: 't3', type: 'SELL', date: '2026-03-04' }),
    transaction({ id: 't2', date: '2026-03-02' }),
    transaction({ id: 't1', date: '2026-03-02' }),
  ])

  expect(marks.map(({ kind, transactions }) => [kind, transactions.map(({ id }) => id)])).toEqual([
    ['SELL', ['t3']],
    ['BUY', ['t2', 't1']],
  ])
})

test('a sale goes above a purchase of the same day', () => {
  const marks = marksFor([
    transaction({ id: 't2', type: 'SELL' }),
    transaction({ id: 't1', type: 'BUY' }),
    transaction({ id: 't3', type: 'DIVIDEND' }),
  ])

  expect(marks.map(({ kind, position }) => [kind, position])).toEqual([
    ['SELL', 1],
    ['BUY', 0],
    ['DIVIDEND', 0],
  ])
})

test('taxes and fees have no mark', () => {
  expect(marksFor([transaction({ type: 'TAX' }), transaction({ type: 'FEE' })])).toEqual([])
})
