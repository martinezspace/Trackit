import { useTranslation } from 'react-i18next'
import type { Transaction } from '@/api/instruments'
import { useFormat } from '@/lib/format'

/** "Bought 30", or only "Bought" while amounts are hidden. */
export const useTransactionName = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return ({ type, quantity }: Pick<Transaction, 'type' | 'quantity'>) => {
    const isTrade = type === 'BUY' || type === 'SELL' || type === 'TRANSFER_IN' || type === 'TRANSFER_OUT'
    const name = t(`instruments.type.${type}`)
    return isTrade && quantity !== null && !format.hidden ? `${name} ${format.quantity(quantity)}` : name
  }
}
