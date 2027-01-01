/**
 * Matching the columns of a file from a broker or a bank TrackOwn doesn't know. Both backends answer with the same
 * description of a file (libs/tables), and only what a column can be differs.
 */

export type FileMatch = {
  sheets: string[]
  sheet: number
  topRows: { number: number; cells: string[] }[]
  /** 0 when no row has the names of the columns */
  headerRow: number
  columns: { index: number; name: string | null; examples: string[]; field: string | null }[]
  words: { word: string; count: number; meaning: string | null }[]
  dateOrder: DateOrder
  decimalMark: DecimalMark
  missing: string[]
  remembered: boolean
}

export type DateOrder = 'DAY_FIRST' | 'MONTH_FIRST' | 'YEAR_FIRST'
export type DecimalMark = 'COMMA' | 'POINT'

/** What was chosen so far. The backend guesses whatever is left out. */
export type ColumnMatch = {
  sheet?: number
  headerRow?: number
  columns?: Record<string, string>
  words?: Record<string, string>
  dateOrder?: DateOrder
  decimalMark?: DecimalMark
}

// The names are those of BrokerFields and StatementFields in the backends, in the order they're offered

export const brokerFields = [
  'DATE', 'TIME', 'KIND', 'NAME', 'TICKER', 'ISIN', 'QUANTITY', 'PRICE', 'PRICE_CURRENCY', 'AMOUNT', 'CURRENCY', 'FEE', 'TAX', 'ID',
] as const

export const brokerKinds = [
  'BUY', 'SELL', 'BUY_OR_SELL', 'DIVIDEND', 'INTEREST', 'DEPOSIT', 'WITHDRAWAL', 'DEPOSIT_OR_WITHDRAWAL', 'FEE', 'TAX',
  'TRANSFER_IN', 'TRANSFER_OUT', 'CONVERSION', 'SKIP',
] as const

export const bankFields = [
  'DATE', 'MADE_ON', 'AMOUNT', 'MONEY_IN', 'MONEY_OUT', 'KIND', 'CURRENCY', 'DESCRIPTION', 'OTHER_PARTY', 'OTHER_ACCOUNT', 'BALANCE',
] as const

export const bankKinds = ['IN', 'OUT', 'BY_SIGN', 'SKIP'] as const

/** Several columns can be it. Any other field has only one. */
const repeatable = 'DESCRIPTION'
const days = ['DATE', 'MADE_ON']
const numbers = ['QUANTITY', 'PRICE', 'AMOUNT', 'FEE', 'TAX', 'MONEY_IN', 'MONEY_OUT', 'BALANCE']

/** Everything as it is now, chosen or guessed, so that a change keeps the rest. */
export const matchOf = (file: FileMatch): Required<ColumnMatch> => ({
  sheet: file.sheet,
  headerRow: file.headerRow,
  columns: Object.fromEntries(file.columns.flatMap(({ index, field }) => (field ? [[String(index), field]] : []))),
  words: Object.fromEntries(file.words.flatMap(({ word, meaning }) => (meaning ? [[word, meaning]] : []))),
  dateOrder: file.dateOrder,
  decimalMark: file.decimalMark,
})

/** Another column changes how days or numbers are written, so those are guessed again from it. */
export const withField = (file: FileMatch, index: number, field: string | undefined): ColumnMatch => {
  const { columns, dateOrder, decimalMark, ...rest } = matchOf(file)
  const others = Object.entries(columns).filter(([each, its]) => each !== String(index) && (its !== field || its === repeatable))
  return {
    ...rest,
    columns: Object.fromEntries([...others, ...(field ? [[String(index), field]] : [])]),
    ...(field && days.includes(field) ? {} : { dateOrder }),
    ...(field && numbers.includes(field) ? {} : { decimalMark }),
  }
}

export const withWord = (file: FileMatch, word: string, meaning: string): ColumnMatch => {
  const match = matchOf(file)
  return { ...match, words: { ...match.words, [word]: meaning } }
}
