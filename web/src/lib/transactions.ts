import type { Transaction } from '@/api/instruments'

export type Kind = 'BUY' | 'SELL' | 'DIVIDEND' | 'MONEY' | 'OTHER'

/** Interest, taxes and fees are small, so they share a kind. Shares from another broker were bought there. */
export const kindOf = ({ type }: Pick<Transaction, 'type'>): Kind => {
  if (type === 'BUY' || type === 'TRANSFER_IN') return 'BUY'
  if (type === 'SELL' || type === 'DIVIDEND') return type
  return type === 'DEPOSIT' || type === 'WITHDRAWAL' ? 'MONEY' : 'OTHER'
}

/** The border of a transaction's badge, the same in the list and on the chart. */
export const kindColour: Record<Kind, string> = {
  BUY: 'var(--primary)',
  SELL: 'var(--blue)',
  DIVIDEND: 'var(--profit)',
  MONEY: 'var(--muted-foreground)',
  OTHER: 'var(--muted-foreground)',
}

/** What it did to the account, in PLN. The backend's amounts have no sign. */
export const signedAmount = ({ type, convertedAmount }: Pick<Transaction, 'type' | 'convertedAmount'>): number | null => {
  if (convertedAmount === null) return null
  const isCost = kindOf({ type }) === 'BUY' || type === 'TAX' || type === 'FEE' || type === 'WITHDRAWAL'
  return isCost ? -Number(convertedAmount) : Number(convertedAmount)
}

/** Spending money isn't a loss, so a purchase has no colour. Neither has moving your own money. */
export const amountTone = (transaction: Pick<Transaction, 'type' | 'convertedAmount'>) =>
  kindOf(transaction) !== 'MONEY' && (signedAmount(transaction) ?? 0) > 0 ? 'text-profit' : ''

export type Filter = Kind | 'ALL'

export const filterTransactions = <Each extends Pick<Transaction, 'type'>>(transactions: Each[], filter: Filter) =>
  filter === 'ALL' ? transactions : transactions.filter((each) => kindOf(each) === filter)
