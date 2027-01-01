import { Users } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import type { HouseholdLevel, HouseholdSharing } from '@/api/social'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { BrokerLogo } from './BrokerLogo'
import { OptionRow } from './OptionRow'
import { QueryState } from './QueryState'
import { Switch } from './Switch'
import { NativeSelect, NativeSelectOption } from './ui/native-select'
import { WalletTile } from './WalletTile'

type Props = {
  /** What the list is, for screen readers */
  label: string
  value: HouseholdSharing
  onChange: (value: HouseholdSharing) => void
  disabled?: boolean
}

const bankLevels = ['OFF', 'BALANCE', 'PAYMENTS'] as const

/** Everything a partner can be shown, each on its own: every open account, and what followers see. */
export const HouseholdChoices = ({ label, value, onChange, disabled = false }: Props) => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const bankAccounts = useBankAccounts()
  const levelOf = (id: string) => value.accounts.find(({ accountId }) => accountId === id)?.level
  const share = (accountId: string, level: HouseholdLevel | undefined) => {
    const others = value.accounts.filter((each) => each.accountId !== accountId)
    onChange({ ...value, accounts: level ? [...others, { accountId, level }] : others })
  }

  return (
    <QueryState query={accounts}>
      {(investments) => (
        <ul className="divide-y" aria-label={label}>
          {investments.map(({ id, displayName, brokerName }) => {
            const shared = levelOf(id) === 'HOLDINGS'
            return (
              <OptionRow
                key={id}
                icon={<BrokerLogo name={brokerName} />}
                name={displayName}
                hint={t(shared ? 'household.everythingInIt' : 'household.notShared')}
              >
                <Switch label={displayName} checked={shared} disabled={disabled} onChange={(checked) => share(id, checked ? 'HOLDINGS' : undefined)} />
              </OptionRow>
            )
          })}
          {openInOrder(bankAccounts.data ?? []).map((account) => {
            const level = levelOf(account.id) ?? 'OFF'
            return (
              <OptionRow
                key={account.id}
                icon={<WalletTile />}
                name={bankAccountName(account)}
                hint={t(
                  level === 'PAYMENTS' ? 'household.exceptPersonal' : level === 'BALANCE' ? 'household.paymentsHidden' : 'household.notShared',
                )}
              >
                <NativeSelect
                  className="max-desktop:ml-12"
                  aria-label={bankAccountName(account)}
                  value={level}
                  disabled={disabled}
                  onChange={({ target }) => share(account.id, target.value === 'OFF' ? undefined : (target.value as HouseholdLevel))}
                >
                  {bankLevels.map((each) => (
                    <NativeSelectOption key={each} value={each}>
                      {t(`household.level.${each}`)}
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
              </OptionRow>
            )
          })}
          <OptionRow
            icon={
              <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-secondary text-soft">
                <Users size={17} aria-hidden />
              </span>
            }
            name={t('household.followerView')}
            hint={t('household.followerViewHint')}
          >
            <Switch
              label={t('household.followerView')}
              checked={value.followerView}
              disabled={disabled}
              onChange={(followerView) => onChange({ ...value, followerView })}
            />
          </OptionRow>
        </ul>
      )}
    </QueryState>
  )
}
