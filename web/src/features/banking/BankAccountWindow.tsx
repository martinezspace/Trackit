import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import {
  useBankAccounts,
  useCloseBankAccount,
  useConnections,
  useDeleteBankAccount,
  useDisconnect,
  useRenameBankAccount,
  useReopenBankAccount,
  type BankAccount,
  type BankConnection,
} from '@/api/banking'
import { useShareWithPartner } from '@/api/household'
import { useHousehold, type HouseholdLevel, type HouseholdSharing, type Person } from '@/api/social'
import { ActionRow } from '@/components/ActionRow'
import { DeleteAccount } from '@/components/DeleteAccount'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'

// The button that saves the name is at the bottom of the window, outside its form
const renameForm = 'rename-account'

/**
 * Renaming a bank account, what a partner sees of it, disconnecting its bank, closing and deleting it. Settings opens it
 * for closed accounts.
 */
export const BankAccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { accountId } = useParams()
  const [search] = useSearchParams()
  const accounts = useBankAccounts()
  const connections = useConnections()
  const household = useHousehold().data
  const fromSettings = search.get('from') === 'settings'
  const back = () => navigate(fromSettings ? '/settings/accounts' : `/banking?accounts=${accountId}`)
  // A closed or deleted account can't stay chosen
  const gone = (confirmation: string) => navigate(fromSettings ? '/settings/accounts' : '/banking', { state: { confirmation } })

  return (
    <Window title={t('accounts.edit')} onClose={back}>
      <QueryState query={accounts}>
        {(loaded) => {
          const account = loaded.find(({ id }) => id === accountId)
          if (!account) return <p>{t('accounts.notFound')}</p>
          const connection = connections.data?.find(({ id }) => id === account.connectionId)
          return (
            <div className="grid gap-4">
              <Rename account={account} onDone={back} />
              <div className="divide-y border-t">
                {account.active && household?.partner && (
                  <PartnerSees account={account} partner={household.partner} sharing={household.sharing} />
                )}
                {connection?.status === 'ACTIVE' && <Disconnect connection={connection} onDone={back} />}
                {account.active ? (
                  <Close account={account} onDone={() => gone(t('banking.closed', { name: bankAccountName(account) }))} />
                ) : (
                  <Reopen account={account} onDone={back} />
                )}
                <Delete account={account} onDone={() => gone(t('banking.deleted', { name: bankAccountName(account) }))} />
              </div>
              <WindowActions onCancel={back}>
                <Button type="submit" form={renameForm}>
                  {t('accounts.rename')}
                </Button>
              </WindowActions>
            </div>
          )
        }}
      </QueryState>
    </Window>
  )
}

const Rename = ({ account, onDone }: { account: BankAccount; onDone: () => void }) => {
  const { t } = useTranslation()
  const shown = account.displayName ?? account.name
  const [name, setName] = useState(shown)
  const rename = useRenameBankAccount(account.id)

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (name.trim() === shown) onDone()
    else rename.mutate(name.trim(), { onSuccess: onDone })
  }

  return (
    <form id={renameForm} className="grid gap-4" onSubmit={save}>
      <Field label={t('accounts.name')} hint={t('banking.nameHint', { name: account.name })}>
        {(ids) => <Input {...ids} maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />}
      </Field>
      <ErrorMessage error={rename.error} />
    </form>
  )
}

type PartnerProps = { account: BankAccount; partner: Person; sharing: HouseholdSharing }

const levels = ['OFF', 'BALANCE', 'PAYMENTS'] as const

/** The same choice as in Settings, where every account is. Saved as soon as it's changed. */
const PartnerSees = ({ account, partner, sharing }: PartnerProps) => {
  const { t } = useTranslation()
  const share = useShareWithPartner()
  const { accounts } = share.isPending ? share.variables.sharing : sharing
  const others = sharing.accounts.filter(({ accountId }) => accountId !== account.id)
  const title = t('household.whatSees', { name: partner.displayName })

  const change = (level: string) =>
    share.mutate({
      personId: partner.userId,
      sharing: { ...sharing, accounts: level === 'OFF' ? others : [...others, { accountId: account.id, level: level as HouseholdLevel }] },
    })

  return (
    <ActionRow
      title={title}
      hint={t('household.exceptPersonal')}
      action={
        <NativeSelect
          aria-label={title}
          value={accounts.find(({ accountId }) => accountId === account.id)?.level ?? 'OFF'}
          disabled={share.isPending}
          onChange={(event) => change(event.target.value)}
        >
          {levels.map((level) => (
            <NativeSelectOption key={level} value={level}>
              {t(`household.level.${level}`)}
            </NativeSelectOption>
          ))}
        </NativeSelect>
      }
    >
      <ErrorMessage error={share.error} />
    </ActionRow>
  )
}

const Disconnect = ({ connection, onDone }: { connection: BankConnection; onDone: () => void }) => {
  const { t } = useTranslation()
  const disconnect = useDisconnect()

  return (
    <ActionRow
      title={t('banking.disconnectTitle', { bank: connection.bankName })}
      hint={t('banking.disconnectHint')}
      action={
        <Button variant="outline" disabled={disconnect.isPending} onClick={() => disconnect.mutate(connection.id, { onSuccess: onDone })}>
          {t('banking.disconnect')}
        </Button>
      }
    >
      <ErrorMessage error={disconnect.error} />
    </ActionRow>
  )
}

type PartProps = { account: BankAccount; onDone: () => void }

const Close = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const close = useCloseBankAccount()

  return (
    <ActionRow
      title={t('accounts.closeTitle')}
      hint={t('banking.closeHint')}
      action={
        <Button variant="outline" disabled={close.isPending} onClick={() => close.mutate(account.id, { onSuccess: onDone })}>
          {t('accounts.close')}
        </Button>
      }
    >
      <ErrorMessage error={close.error} />
    </ActionRow>
  )
}

const Reopen = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenBankAccount()

  return (
    <ActionRow
      title={t('accounts.closedTitle')}
      hint={t('banking.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}
      action={
        <Button variant="outline" disabled={reopen.isPending} onClick={() => reopen.mutate(account.id, { onSuccess: onDone })}>
          {t('accounts.reopen')}
        </Button>
      }
    >
      <ErrorMessage error={reopen.error} />
    </ActionRow>
  )
}

const Delete = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const remove = useDeleteBankAccount()
  return (
    <DeleteAccount
      name={bankAccountName(account)}
      hint={t('banking.deleteHint')}
      deleting={remove.isPending}
      error={remove.error}
      onDelete={() => remove.mutate(account.id, { onSuccess: onDone })}
    />
  )
}
