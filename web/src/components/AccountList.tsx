import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { usePortfolio } from '@/api/portfolio'
import { datesOf } from '@/lib/period'
import { AccountRows } from './AccountRows'
import { BrokerLogo } from './BrokerLogo'

/** The investment accounts, in the menu or in the window that opens on a smaller screen. */
export const AccountList = ({ onChoose }: { onChoose?: () => void }) => {
  const { t } = useTranslation()
  const accounts = useAccounts().data ?? []
  const today = usePortfolio([], datesOf('1D')).data

  return (
    <AccountRows
      section="investments"
      accounts={accounts.map(({ id, displayName, brokerName }) => {
        const now = today?.accounts.find(({ accountId }) => accountId === id)
        return {
          id,
          name: displayName,
          logo: <BrokerLogo name={brokerName} small />,
          value: now?.performance.value ?? null,
          problem: now?.missingOlderTransactions ? t('needs.mark') : undefined,
        }
      })}
      total={today?.performance.value ?? null}
      onChoose={onChoose}
    />
  )
}
