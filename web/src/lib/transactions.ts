import type { Transaction } from '@/api/instruments'

export type Kind = 'BUY' | 'SELL' | 'DIVIDEND' | 'MONEY' | 'OTHER'

/** The user's own money moving, or changing currency. */
const moneyTypes: Transaction['type'][] = ['DEPOSIT', 'WITHDRAWAL', 'CONVERSION_IN', 'CONVERSION_OUT']

/** Interest, taxes and fees are small, so they share a kind. Shares from another broker were bought there. */
export const kindOf = ({ type }: Pick<Transaction, 'type'>): Kind => {
  if (type === 'BUY' || type === 'TRANSFER_IN') return 'BUY'
  if (type === 'SELL' || type === 'DIVIDEND') return type
  if (type === 'TRANSFER_OUT') return 'SELL'
  return moneyTypes.includes(type) ? 'MONEY' : 'OTHER'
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
  const isCost = kindOf({ type }) === 'BUY' || type === 'TAX' || type === 'FEE' || type === 'WITHDRAWAL' || type === 'CONVERSION_OUT'
  return isCost ? -Number(convertedAmount) : Number(convertedAmount)
}

/** Spending money isn't a loss, so a purchase has no colour. Neither has moving your own money or shares. */
export const amountTone = (transaction: Pick<Transaction, 'type' | 'convertedAmount'>) =>
  kindOf(transaction) !== 'MONEY' && transaction.type !== 'TRANSFER_OUT' && (signedAmount(transaction) ?? 0) > 0 ? 'text-profit' : ''

export type Filter = Kind | 'ALL'

export const filterTransactions = <Each extends Pick<Transaction, 'type'>>(transactions: Each[], filter: Filter) =>
  filter === 'ALL' ? transactions : transactions.filter((each) => kindOf(each) === filter)
