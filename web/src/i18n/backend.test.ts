import { expect, test } from 'vitest'
import { backendText } from './backend'

test.each([
  ["'Amount' isn't a number", '„Amount” nie jest liczbą'],
  [
    "This doesn't look like a Trading 212 export: it has no 'Action' and 'Time' columns",
    'To nie wygląda na eksport z Trading 212: brakuje kolumn „Action” i „Time”',
  ],
  ["Couldn't find a table with the columns Type, Time", 'Brakuje tabeli z kolumnami Type, Time'],
])('%s is translated', (english, polish) => {
  expect(backendText(english, 'pl')).toBe(polish)
})

test('a sentence without a translation stays in English', () => {
  expect(backendText("Nobody's 'sentence'", 'pl')).toBe('Nobody\'s “sentence”')
})
