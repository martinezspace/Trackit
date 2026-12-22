import { useState, type FormEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import {
  useCloseAccount,
  useDeleteAccount,
  useEveryAccount,
  useRenameAccount,
  useReopenAccount,
  type Account,
} from '@/api/accounts'
import { useIsEmpty, usePortfolio } from '@/api/portfolio'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'

/** Renaming, closing or reopening, and deleting an account, over its page. */
export const AccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { accountId } = useParams()
  const accounts = useEveryAccount()
  const back = () => navigate(`/investments/accounts/${accountId}`)

  return (
    <Window title={t('accounts.edit')} onClose={back}>
      <QueryState query={accounts}>
        {(loaded) => {
          const account = loaded.find(({ id }) => id === accountId)
          if (!account) return <p>{t('accounts.notFound')}</p>
          return (
            <div className="grid gap-6">
              <Rename account={account} onDone={back} />
              {account.active ? <Close account={account} onDone={back} /> : <Reopen account={account} onDone={back} />}
              <Delete account={account} onDone={() => navigate('/investments', { replace: true })} />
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
    rename.mutate(name.trim(), { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={save}>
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
      <Button type="submit" disabled={rename.isPending || name.trim() === account.displayName}>
        {t(rename.isPending ? 'accounts.saving' : 'accounts.rename')}
      </Button>
    </form>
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

const Close = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const close = useCloseAccount()
  const value = usePortfolio([account.id], datesOf('1D')).data?.performance.value
  const holdsSomething = value !== undefined && value !== null && Number(value) !== 0
  const isEmpty = useIsEmpty(account.id)

  return (
    <Part id="close-account" title={t('accounts.close')} hint={t('accounts.closeHint')}>
      {isEmpty && <p className="text-sm">{t('accounts.closeEmpty')}</p>}
      {holdsSomething && <p className="text-sm">{t('accounts.closeHolds', { value: format.money(value) })}</p>}
      <ErrorMessage error={close.error} />
      <Button variant="outline" disabled={close.isPending} onClick={() => close.mutate(account.id, { onSuccess: onDone })}>
        {t('accounts.close')}
      </Button>
    </Part>
  )
}

const Reopen = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const reopen = useReopenAccount()

  return (
    <Part
      id="reopen-account"
      title={t('accounts.reopen')}
      hint={t('accounts.closedOn', { date: account.closedOn ? format.date(account.closedOn) : '' })}
    >
      <ErrorMessage error={reopen.error} />
      <Button variant="outline" disabled={reopen.isPending} onClick={() => reopen.mutate(account.id, { onSuccess: onDone })}>
        {t('accounts.reopen')}
      </Button>
    </Part>
  )
}

/** Can't be undone, so the name has to be typed first. */
const Delete = ({ account, onDone }: PartProps) => {
  const { t } = useTranslation()
  const [typed, setTyped] = useState('')
  const remove = useDeleteAccount()
  const confirmed = typed.trim() === account.displayName.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (confirmed) remove.mutate(account.id, { onSuccess: onDone })
  }

  return (
    <Part id="delete-account" title={t('accounts.deleteTitle')} hint={t('accounts.deleteHint')}>
      <form className="grid gap-2.5" onSubmit={submit}>
        <Field label={t('accounts.deleteType', { name: account.displayName })}>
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
