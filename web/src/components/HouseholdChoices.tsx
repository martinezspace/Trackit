import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import type { HouseholdLevel, HouseholdSharing } from '@/api/social'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { QueryState } from './QueryState'
import { SegmentedControl } from './SegmentedControl'
import { Switch } from './Switch'

type Props = {
  /** Who will see it */
  name: string
  value: HouseholdSharing
  onChange: (value: HouseholdSharing) => void
  disabled?: boolean
}

/** Everything a partner can be shown, each on its own: what followers see, and every open account. */
export const HouseholdChoices = ({ name, value, onChange, disabled = false }: Props) => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const bankAccounts = useBankAccounts()
  const levelOf = (id: string) => value.accounts.find(({ accountId }) => accountId === id)?.level
  const share = (accountId: string, level: HouseholdLevel | undefined) => {
    const others = value.accounts.filter((each) => each.accountId !== accountId)
    onChange({ ...value, accounts: level ? [...others, { accountId, level }] : others })
  }

  return (
    <div className="grid grid-cols-1 gap-5">
      <Choice name={t('household.followerView')} hint={t('household.followerViewHint')}>
        <Switch
          label={t('household.followerView')}
          checked={value.followerView}
          disabled={disabled}
          onChange={(followerView) => onChange({ ...value, followerView })}
        />
      </Choice>
      <Group title={t('household.bankAccounts')} hint={t('household.bankAccountsHint', { name })}>
        <QueryState query={bankAccounts}>
          {(loaded) => (
            <List empty={t('household.noBankAccounts')}>
              {openInOrder(loaded).map((account) => (
                <Choice key={account.id} name={bankAccountName(account)} inList>
                  <SegmentedControl
                    label={bankAccountName(account)}
                    options={[
                      { value: 'OFF', text: t('household.level.OFF') },
                      { value: 'BALANCE', text: t('household.level.BALANCE') },
                      { value: 'PAYMENTS', text: t('household.level.PAYMENTS') },
                    ]}
                    value={levelOf(account.id) ?? 'OFF'}
                    onChange={(level) => {
                      if (!disabled) share(account.id, level === 'OFF' ? undefined : (level as HouseholdLevel))
                    }}
                  />
                </Choice>
              ))}
            </List>
          )}
        </QueryState>
      </Group>
      <Group title={t('household.investmentAccounts')} hint={t('household.investmentAccountsHint')}>
        <QueryState query={accounts}>
          {(loaded) => (
            <List empty={t('household.noInvestmentAccounts')}>
              {loaded.map((account) => (
                <Choice key={account.id} name={account.displayName} inList>
                  <Switch
                    label={account.displayName}
                    checked={levelOf(account.id) === 'HOLDINGS'}
                    disabled={disabled}
                    onChange={(checked) => share(account.id, checked ? 'HOLDINGS' : undefined)}
                  />
                </Choice>
              ))}
            </List>
          )}
        </QueryState>
      </Group>
    </div>
  )
}

const Group = ({ title, hint, children }: { title: string; hint: string; children: ReactNode }) => (
  <section className="grid grid-cols-1 gap-1" aria-label={title}>
    <h3 className="font-semibold">{title}</h3>
    <p className="text-sm text-muted-foreground">{hint}</p>
    {children}
  </section>
)

const List = ({ empty, children }: { empty: string; children: ReactNode[] }) =>
  children.length ? <ul className="divide-y">{children}</ul> : <p className="py-1 text-muted-foreground">{empty}</p>

type ChoiceProps = { name: string; hint?: string; inList?: boolean; children: ReactNode }

const Choice = ({ name, hint, inList = false, children }: ChoiceProps) => {
  const Row = inList ? 'li' : 'div'
  return (
    <Row className="flex min-h-13 flex-wrap items-center justify-between gap-x-3.5 gap-y-1 py-1">
      <span className="grid min-w-0 flex-1 basis-40">
        <span className={`break-words ${inList ? 'font-medium' : 'font-semibold'}`}>{name}</span>
        {hint && <span className="text-sm text-muted-foreground">{hint}</span>}
      </span>
      {children}
    </Row>
  )
}
