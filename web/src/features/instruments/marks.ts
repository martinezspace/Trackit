import type { Transaction } from '@/api/instruments'
import { kindOf, type Kind } from '@/lib/transactions'

/** Trades or dividends of one day, as one mark on the chart. */
export type Mark = {
  key: string
  date: string
  kind: Kind
  /** The newest first */
  transactions: Transaction[]
  /** How many marks above the line it is, or below it when negative. Most are on it. */
  position: number
}

/** Marks of one day don't cover each other: a sale goes above a purchase, and a dividend below both. */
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
    const has = (kind: Kind) => marks.has(`${mark.date} ${kind}`)
    if (mark.kind === 'SELL' && has('BUY')) mark.position = 1
    if (mark.kind === 'DIVIDEND' && (has('BUY') || has('SELL'))) mark.position = -1
  }
  return [...marks.values()]
}
