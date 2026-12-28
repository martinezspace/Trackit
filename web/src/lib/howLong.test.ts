import { expect, test } from 'vitest'
import type { SummaryFlow } from '@/api/banking'
import { howLong, usualMonths } from './howLong'

const today = new Date(2026, 11, 28)
const spent = (month: string, amount: string | null, changes: Partial<SummaryFlow> = {}): SummaryFlow => ({
  month,
  categoryId: null,
  kind: 'SPENDING',
  direction: 'OUTBOUND',
  amount,
  count: 1,
  ...changes,
})

test('a usual month is an average of the last 12 full ones', () => {
  expect(usualMonths(today)).toEqual({ from: '2025-12-01', to: '2026-11-30' })
  const flows = [spent('2025-12', '12000'), spent('2026-11', '12000'), spent('2026-11', '9000', { kind: 'TRANSFER' }), spent('2026-12', '5000')]

  expect(howLong(48_000, { flows, firstDate: '2024-01-15' }, today)).toEqual({ lasts: 24, monthly: 2000, months: 12 })
})

test('a shorter history counts only its full months', () => {
  const flows = [spent('2026-08', '1'), spent('2026-09', '3000'), spent('2026-10', '3000'), spent('2026-11', '3000')]

  expect(howLong(9000, { flows, firstDate: '2026-08-20' }, today)).toEqual({ lasts: 3, monthly: 3000, months: 3 })
  expect(howLong(9000, { flows, firstDate: '2026-09-02' }, today)).toBeNull()
})

test('nothing is said when something is unknown or nothing was spent', () => {
  const known = { flows: [spent('2026-10', '100')], firstDate: '2024-01-15' }

  expect(howLong(null, known, today)).toBeNull()
  expect(howLong(-5, known, today)).toBeNull()
  expect(howLong(100, { ...known, flows: [spent('2026-10', null)] }, today)).toBeNull()
  expect(howLong(100, { ...known, flows: [] }, today)).toBeNull()
  expect(howLong(100, { ...known, firstDate: null }, today)).toBeNull()
})
