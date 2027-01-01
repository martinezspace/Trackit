import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import { bankAccountName, openInOrder } from './bankAccounts'

/** Banking lists bank accounts, Investments the other ones */
export const useListedAccounts = (section: 'investments' | 'banking') => {
  const investment = useAccounts().data ?? []
  const bank = openInOrder(useBankAccounts().data ?? [])
  return section === 'banking'
    ? bank.map((account) => ({ id: account.id, name: bankAccountName(account) }))
    : investment.map(({ id, displayName }) => ({ id, name: displayName }))
}
