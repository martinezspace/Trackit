import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import {
  useCloseAccount,
  useDeleteAccount,
  useEveryAccount,
  useRenameAccount,
  useReopenAccount,
  type Account,
} from '@/api/accounts'
import { useIsEmpty, usePortfolio } from '@/api/portfolio'
import { ActionRow } from '@/components/ActionRow'
import { DeleteAccount } from '@/components/DeleteAccount'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { useCloseWindow } from '@/lib/useLeave'

// The button that saves the name is at the bottom of the window, outside its form
const renameForm = 'rename-account'

/** Renaming, closing or reopening, and deleting an account, over its page. */
export const AccountWindow = () => {
  const { t } = useTranslation()
  const { accountId } = useParams()
  const accounts = useEveryAccount()
  const { close, leaveFor } = useCloseWindow(`/investments/accounts/${accountId}`)

  return (
    <Window title={t('accounts.edit')} onClose={close}>
      <QueryState query={accounts}>
        {(loaded) => {
          const account = loaded.find(({ id }) => id === accountId)
          if (!account) return <p>{t('accounts.notFound')}</p>
          return (
            <div className="grid gap-4">
              <Rename account={account} onDone={close} />
              <div className="divide-y border-t">
                {account.active ? <Close account={account} onDone={close} /> : <Reopen account={account} onDone={close} />}
                <Delete account={account} onDone={() => leaveFor('/investments')} />
              </div>
              <WindowActions onCancel={close}>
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

type PartProps = { account: Account; onDone: () => void }

const Rename = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const [name, setName] = useState(account.displayName)
  const rename = useRenameAccount(account.id)

  const save = (event: FormEvent) => {
    event.preventDefault()
    if (name.trim() === account.displayName) onDone()
    else rename.mutate(name.trim(), { onSuccess: onDone })
  }

  return (
    <form id={renameForm} className="grid gap-4" onSubmit={save}>
      <Field label={t('accounts.name')} hint={t('accounts.nameHint')}>
        {(ids) => (
          <Input
            {...ids}
            required
            // Not only spaces
            pattern=".*\S.*"
            maxLength={100}
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        )}
      </Field>
      <ErrorMessage error={rename.error} />
    </form>
  )
}

const Close = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const close = useCloseAccount()
  const value = usePortfolio([account.id], datesOf('1D')).data?.performance.value
  const holdsSomething = value !== undefined && value !== null && Number(value) !== 0
  const isEmpty = useIsEmpty(account.id)

  return (
    <ActionRow
      title={t('accounts.closeTitle')}
      hint={[
        t('accounts.closeHint'),
        isEmpty && t('accounts.closeEmpty'),
        holdsSomething && t('accounts.closeHolds', { value: format.money(value) }),
      ]
        .filter(Boolean)
        .join(' ')}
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
  const reopen = useReopenAccount()

  return (
    <ActionRow
      title={t('accounts.closedTitle')}
      hint={t('accounts.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}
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
  const remove = useDeleteAccount()
  return (
    <DeleteAccount
      name={account.displayName}
      hint={t('accounts.deleteHint')}
      deleting={remove.isPending}
      error={remove.error}
      onDelete={() => remove.mutate(account.id, { onSuccess: onDone })}
    />
  )
}
