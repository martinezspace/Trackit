import type { Transaction } from '@/api/instruments'
import { kindOf, type Kind } from '@/lib/transactions'

/** Trades or dividends of one day, as one mark on the chart. */
export type Mark = {
  key: string
  date: string
  kind: Kind
  /** The newest first */
  transactions: Transaction[]
  /** How many marks are between this one and the line, on the same side */
  position: number
}

/** Trades go above the line and dividends below it, so they don't cover each other on the same day. */
export const marksFor = (transactions: Transaction[]): Mark[] => {
  const marks = new Map<string, Mark>()
  for (const transaction of transactions) {
    const kind = kindOf(transaction)
    if (kind === 'OTHER' || kind === 'MONEY') continue
    const key = `${transaction.date} ${kind}`
    const mark = marks.get(key)
    if (mark) mark.transactions.push(transaction)
    else marks.set(key, { key, date: transaction.date, kind, transactions: [transaction], position: 0 })
  }
  for (const mark of marks.values()) {
    if (mark.kind === 'SELL' && marks.has(`${mark.date} BUY`)) mark.position = 1
  }
  return [...marks.values()]
}
