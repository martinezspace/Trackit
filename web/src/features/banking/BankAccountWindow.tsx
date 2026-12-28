import { useState, type FormEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import {
  useBankAccounts,
  useCloseBankAccount,
  useConnections,
  useDeleteBankAccount,
  useReopenBankAccount,
  useDisconnect,
  useRenameBankAccount,
  type BankAccount,
  type BankConnection,
} from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Window } from '@/components/Window'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { bankAccountName } from '@/lib/bankAccounts'
import { useFormat } from '@/lib/format'

/** Renaming a bank account, disconnecting its bank, closing and deleting it. Settings opens it for closed accounts. */
export const BankAccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { accountId } = useParams()
  const [search] = useSearchParams()
  const accounts = useBankAccounts()
  const connections = useConnections()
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
            <div className="grid gap-6">
              <Rename account={account} onDone={back} />
              {connection?.status === 'ACTIVE' && <Disconnect connection={connection} onDone={back} />}
              {account.active ? (
                <Close account={account} onDone={() => gone(t('banking.closed', { name: bankAccountName(account) }))} />
              ) : (
                <Reopen account={account} onDone={back} />
              )}
              <Delete account={account} onDone={() => gone(t('banking.deleted', { name: bankAccountName(account) }))} />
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
    rename.mutate(name.trim(), { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={save}>
      <Field label={t('accounts.name')} hint={t('banking.nameHint', { name: account.name })}>
        {(ids) => <Input {...ids} maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />}
      </Field>
      <ErrorMessage error={rename.error} />
      <Button type="submit" disabled={rename.isPending || name.trim() === shown}>
        {t(rename.isPending ? 'banking.saving' : 'accounts.rename')}
      </Button>
    </form>
  )
}

const Disconnect = ({ connection, onDone }: { connection: BankConnection; onDone: () => void }) => {
  const { t } = useTranslation()
  const disconnect = useDisconnect()

  return (
    <Part id="disconnect" title={t('banking.disconnectTitle', { bank: connection.bankName })} hint={t('banking.disconnectHint')}>
      <ErrorMessage error={disconnect.error} />
      <Button
        variant="outline"
        className="justify-self-start"
        disabled={disconnect.isPending}
        onClick={() => disconnect.mutate(connection.id, { onSuccess: onDone })}
      >
        {t('banking.disconnect')}
      </Button>
    </Part>
  )
}

type PartProps = { account: BankAccount; onDone: () => void }

const Close = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const close = useCloseBankAccount()

  return (
    <Part id="close-account" title={t('accounts.close')} hint={t('banking.closeHint')}>
      <ErrorMessage error={close.error} />
      <Button
        variant="outline"
        className="justify-self-start"
        disabled={close.isPending}
        onClick={() => close.mutate(account.id, { onSuccess: onDone })}
      >
        {t('accounts.close')}
      </Button>
    </Part>
  )
}

const Reopen = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenBankAccount()

  return (
    <Part
      id="reopen-account"
      title={t('accounts.reopen')}
      hint={t('banking.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}
    >
      <ErrorMessage error={reopen.error} />
      <Button
        variant="outline"
        className="justify-self-start"
        disabled={reopen.isPending}
        onClick={() => reopen.mutate(account.id, { onSuccess: onDone })}
      >
        {t('accounts.reopen')}
      </Button>
    </Part>
  )
}

/** Can't be undone, so the name has to be typed first. */
const Delete = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const [typed, setTyped] = useState('')
  const remove = useDeleteBankAccount()
  const name = bankAccountName(account)
  const confirmed = typed.trim() === name.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (confirmed) remove.mutate(account.id, { onSuccess: onDone })
  }

  return (
    <Part id="delete-account" title={t('accounts.deleteTitle')} hint={t('banking.deleteHint')}>
      <form className="grid gap-2.5" onSubmit={submit}>
        <Field label={t('accounts.deleteType', { name })}>
          {(ids) => <Input {...ids} autoComplete="off" value={typed} onChange={(event) => setTyped(event.target.value)} />}
        </Field>
        <ErrorMessage error={remove.error} />
        <Button type="submit" variant="destructive" disabled={!confirmed || remove.isPending}>
          {t('accounts.delete')}
        </Button>
      </form>
    </Part>
  )
}

const Part = ({ id, title, hint, children }: { id: string; title: string; hint: string; children: ReactNode }) => (
  <section className="grid gap-2.5 border-t pt-5" aria-labelledby={id}>
    <h3 id={id} className="font-semibold">
      {title}
    </h3>
    <p className="text-sm text-muted-foreground">{hint}</p>
    {children}
  </section>
)
