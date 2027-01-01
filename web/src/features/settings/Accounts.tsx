import { Landmark, Plus } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useEveryAccount, useReopenAccount } from '@/api/accounts'
import { useBankAccounts, useConnections, useReopenBankAccount, type BankAccount, type BankConnection } from '@/api/banking'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { FixConnection } from '@/components/FixConnection'
import { ListRow } from '@/components/ListRow'
import { Button } from '@/components/ui/button'
import { WalletTile } from '@/components/WalletTile'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { problemOf } from '@/lib/bankConnections'
import { useFormat } from '@/lib/format'
import { Group, SettingsTopic } from './SettingsTopic'

const investmentEdit = (id: string) => `/investments/accounts/${id}/edit`
const bankEdit = (id: string) => `/banking/accounts/${id}/edit?from=settings`

/** Every account the user has, each opening the window to rename, close or delete it, with closed ones last */
export const Accounts = () => {
  const { t } = useTranslation()
  const accounts = useEveryAccount().data ?? []
  const bankAccounts = useBankAccounts().data ?? []
  const open = accounts.filter(({ active }) => active)

  return (
    <SettingsTopic topic="accounts">
      {open.length > 0 && (
        <Group title={t('settings.investments')}>
          <ul className="divide-y">
            {open.map(({ id, displayName, brokerName, accountType }) => (
              <ListRow
                key={id}
                icon={<BrokerLogo name={brokerName} />}
                name={displayName}
                detail={[t(`accounts.type.${accountType}`), brokerName].join(', ')}
                aside={<Edit />}
                to={investmentEdit(id)}
              />
            ))}
          </ul>
        </Group>
      )}
      <Banks accounts={openInOrder(bankAccounts)} />
      <Closed investments={accounts.filter(({ active }) => !active)} banks={bankAccounts.filter(({ active }) => !active)} />
      <div className="flex flex-wrap gap-2.5">
        <ButtonLink to="/investments/accounts/new">
          <Plus aria-hidden />
          {t('settings.addInvestmentAccount')}
        </ButtonLink>
        <ButtonLink variant="outline" to="/banking/connect">
          <Plus aria-hidden />
          {t('settings.addBank')}
        </ButtonLink>
      </div>
    </SettingsTopic>
  )
}

const Edit = () => <span className="text-base font-semibold text-primary">{useTranslation().t('settings.edit')}</span>

/** Each connected bank with its accounts, then the accounts that only files fill */
const Banks = ({ accounts }: { accounts: BankAccount[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const connections = (useConnections().data ?? []).filter(({ id }) => accounts.some(({ connectionId }) => connectionId === id))
  const without = accounts.filter(({ connectionId }) => !connections.some(({ id }) => id === connectionId))
  if (!accounts.length) return null

  const rowOf = (account: BankAccount, updated: string) => (
    <ListRow
      key={account.id}
      icon={<WalletTile />}
      name={bankAccountName(account)}
      detail={[updated, account.iban && `·· ${account.iban.slice(-4)}`].filter(Boolean).join(', ')}
      aside={<Edit />}
      to={bankEdit(account.id)}
    />
  )
  return (
    <Group title={t('settings.banks')}>
      <ul className="divide-y">
        {connections.map((connection) => [
          <Bank key={connection.id} connection={connection} />,
          ...accounts
            .filter(({ connectionId }) => connectionId === connection.id)
            .map((account) =>
              rowOf(
                account,
                connection.lastSyncedAt ? t('settings.updated', { when: format.ago(`${connection.lastSyncedAt}Z`) }) : t('settings.notUpdatedYet'),
              ),
            ),
        ])}
        {without.map((account) => rowOf(account, t('settings.fromFiles')))}
      </ul>
    </Group>
  )
}

const Bank = ({ connection }: { connection: BankConnection }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const problem = problemOf(connection)
  const isOver = connection.status === 'REVOKED' || problem === 'ended'
  const until = connection.consentExpiresAt && format.date(connection.consentExpiresAt.slice(0, 10))
  const state = isOver
    ? t('settings.accessEnded')
    : problem === 'stale'
      ? t('settings.stale')
      : until && t(problem === 'ending' ? 'settings.accessEnds' : 'settings.accessUntil', { date: until })

  return (
    <ListRow
      icon={
        <span className={`grid size-9 shrink-0 place-items-center rounded-lg bg-secondary ${problem ? 'text-primary' : 'text-soft'}`}>
          <Landmark size={18} aria-hidden />
        </span>
      }
      name={connection.bankName}
      detail={<span className={problem || isOver ? 'text-primary' : ''}>{state}</span>}
      action={
        connection.status === 'REVOKED' ? (
          <ButtonLink variant="plain" to="/banking/connect">
            {t('banking.connectAgain')}
          </ButtonLink>
        ) : (
          <FixConnection connection={connection} problem={problem} />
        )
      }
    />
  )
}

type ClosedProps = { investments: NonNullable<ReturnType<typeof useEveryAccount>['data']>; banks: BankAccount[] }

/** They left the menu, and what they were still counts. */
const Closed = ({ investments, banks }: ClosedProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenAccount()
  const reopenBank = useReopenBankAccount()
  if (!investments.length && !banks.length) return null

  const row = (id: string, icon: ReactNode, name: string, closedOn: string | null, to: string, action: { mutate: (id: string) => void; isPending: boolean }) => (
    <ListRow
      key={id}
      icon={icon}
      name={name}
      detail={t('settings.closedOn', { date: closedOn ? format.date(closedOn) : '–' })}
      to={to}
      action={
        <Button variant="plain" disabled={action.isPending} aria-label={t('settings.reopenIt', { name })} onClick={() => action.mutate(id)}>
          {t('accounts.reopen')}
        </Button>
      }
    />
  )
  return (
    <Group title={t('settings.closed')}>
      <ul className="divide-y">
        {investments.map(({ id, displayName, brokerName, closedOn }) =>
          row(id, <BrokerLogo name={brokerName} />, displayName, closedOn, investmentEdit(id), reopen),
        )}
        {banks.map((account) => row(account.id, <WalletTile />, bankAccountName(account), account.closedOn, bankEdit(account.id), reopenBank))}
      </ul>
      <ErrorMessage error={reopen.error ?? reopenBank.error} />
    </Group>
  )
}
