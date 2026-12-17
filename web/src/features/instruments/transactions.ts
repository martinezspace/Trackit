import type { Transaction } from '@/api/instruments'

export type Kind = 'BUY' | 'SELL' | 'DIVIDEND' | 'OTHER'

/** Taxes and fees on their own are rare, so they're only in the full list. */
export const kindOf = ({ type }: Transaction): Kind =>
  type === 'BUY' || type === 'SELL' || type === 'DIVIDEND' ? type : 'OTHER'

/** The border of a transaction's badge, the same in the list and on the chart. */
export const kindColour: Record<Kind, string> = {
  BUY: 'var(--primary)',
  SELL: 'var(--blue)',
  DIVIDEND: 'var(--profit)',
  OTHER: 'var(--muted-foreground)',
}

/** What it did to the account, in PLN. The backend's amounts have no sign. */
export const signedAmount = ({ type, amountPln }: Transaction): number | null => {
  if (amountPln === null) return null
  const isCost = type === 'BUY' || type === 'TAX' || type === 'FEE' || type === 'WITHDRAWAL'
  return isCost ? -Number(amountPln) : Number(amountPln)
}

/** Spending money isn't a loss, so a purchase has no colour. */
export const amountTone = (transaction: Transaction) => ((signedAmount(transaction) ?? 0) > 0 ? 'text-profit' : '')

export const filters = ['ALL', 'BUY', 'SELL', 'DIVIDEND'] as const
export type Filter = (typeof filters)[number]

export const filterTransactions = (transactions: Transaction[], filter: Filter) =>
  filter === 'ALL' ? transactions : transactions.filter((each) => kindOf(each) === filter)
