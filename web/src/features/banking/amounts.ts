import type { BankTransaction } from '@/api/banking'

export const signedAmount = ({ amount, direction }: Pick<BankTransaction, 'amount' | 'direction'>) =>
  Number(amount) * (direction === 'INBOUND' ? 1 : -1)

/** Green when money came in. Moving one's own money isn't a gain. */
export const toneOfTransaction = ({ direction, kind }: Pick<BankTransaction, 'direction' | 'kind'>) =>
  direction === 'INBOUND' && kind !== 'TRANSFER' ? 'text-profit' : ''
