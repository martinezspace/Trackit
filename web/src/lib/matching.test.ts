import { expect, test } from 'vitest'
import { fileMatch } from '@/test/backend'
import { withField, withWord } from './matching'

test('a field that only one column can be moves to the newly chosen one', () => {
  const match = withField(fileMatch(), 2, 'DATE')

  expect(match.columns).toEqual({ 1: 'KIND', 2: 'DATE' })
  // How days are written is guessed again, from the new column
  expect(match).not.toHaveProperty('dateOrder')
  expect(match.decimalMark).toBe('COMMA')
})

test('several columns can be the description', () => {
  const file = fileMatch()
  file.columns[0]!.field = 'DESCRIPTION'

  expect(withField(file, 2, 'DESCRIPTION').columns).toEqual({ 0: 'DESCRIPTION', 1: 'KIND', 2: 'DESCRIPTION' })
})

test("a column can be left out, and a word's meaning changed, with the rest kept", () => {
  expect(withField(fileMatch(), 1, undefined).columns).toEqual({ 0: 'DATE' })
  expect(withWord(fileMatch(), 'Rebate', 'SKIP').words).toEqual({ Buy: 'BUY', Rebate: 'SKIP' })
})
