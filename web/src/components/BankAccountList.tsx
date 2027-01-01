import { Landmark } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useBankAccounts, useBankSummary, useConnections } from '@/api/banking'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { problemOf } from '@/lib/bankConnections'
import { AccountRows } from './AccountRows'

const today = () => new Date().toLocaleDateString('sv')

/** The open bank accounts with today's balance in the main currency. */
export const BankAccountList = ({ onChoose }: { onChoose?: () => void }) => {
  const { t } = useTranslation()
  const accounts = openInOrder(useBankAccounts().data ?? [])
  const connections = useConnections().data ?? []
  // Only balances: a period of one day has no flows worth fetching
  const day = today()
  const balances = useBankSummary([], day, day).data
  const balanceOf = (id: string) => balances?.accounts.find(({ accountId }) => accountId === id)?.balance ?? null
  const all = accounts.map(({ id }) => balanceOf(id))
  const total = all.includes(null) ? null : String(all.reduce((sum, each) => sum + Number(each), 0))

  return (
    <AccountRows
      section="banking"
      accounts={accounts.map((account) => {
        const connection = connections.find(({ id }) => id === account.connectionId)
        return {
          id: account.id,
          name: bankAccountName(account),
          logo: (
            <span className="grid size-6 shrink-0 place-items-center rounded-sm bg-muted text-soft">
              <Landmark size={14} aria-hidden />
            </span>
          ),
          value: balanceOf(account.id),
          problem: connection && problemOf(connection) ? t('needs.mark') : undefined,
        }
      })}
      total={total}
      onChoose={onChoose}
    />
  )
}
