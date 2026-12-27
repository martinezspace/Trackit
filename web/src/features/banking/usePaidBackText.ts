import { useTranslation } from 'react-i18next'
import type { BankTransaction } from '@/api/banking'
import { useFormat } from '@/lib/format'

/** "7,000.00 PLN paid back", with more than one currency when there was. Nothing when nobody paid back. */
export const usePaidBackText = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return (sums: BankTransaction['paidBack']) =>
    sums.length
      ? t('banking.paidBackSum', { amount: sums.map(({ amount, currency }) => `${format.money(amount)} ${currency}`).join(' + ') })
      : undefined
}
