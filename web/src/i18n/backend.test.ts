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

// As the parsers write them
test.each([
  "This doesn't look like an activity statement from Interactive Brokers. Download it as CSV and in English",
  "This doesn't look like the account statement of Revolut's investments",
  "This doesn't look like an account statement from DEGIRO",
  "This is DEGIRO's list of transactions. Import the account statement (Account.csv) instead, which has the trades and the money too",
  "A change the company made to its shares, such as a split or a merger. TrackIt gets splits with the prices, and the others aren't supported yet",
  'It was taken back later, or takes something back, so together they change nothing',
  'No money moved, so it changes nothing',
  "The quantity and price don't give the amount",
  'The row has no currency',
  "An amount isn't a number",
  "This doesn't look like a file with trades or money operations from BOSSA",
  "This doesn't look like a report of transactions from PKO's brokerage house",
  "This doesn't look like a history of transactions or money from ING's brokerage house",
  'The trades are in the other file',
  'The exchange cancelled this trade',
  "Shares bought in a public offering can't be read yet, so they're missing here",
  "Shares that were bought back can't be read yet, so they still count as held",
  "TrackIt doesn't recognise this file. It reads the CSV history from Erste, mBank, PKO, ING, Millennium, Pekao, Alior and Revolut.",
])('"%s" has a Polish version', (english) => {
  expect(backendText(english, 'pl')).not.toBe(english)
  // The services still call the app by its first name
  expect(backendText(english, 'en')).toBe(english.replaceAll('TrackIt', 'TrackOwn'))
})

test('a sentence without a translation stays in English', () => {
  expect(backendText("Nobody's 'sentence'", 'pl')).toBe('Nobody\'s “sentence”')
})
