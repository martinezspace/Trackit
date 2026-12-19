import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useAccounts, useCloseAccount, useRenameAccount, type Account } from '@/api/accounts'
import { usePortfolio } from '@/api/portfolio'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'

/** Renaming and closing an open account, over its page. */
export const AccountWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { accountId } = useParams()
  const account = useAccounts().data?.find(({ id }) => id === accountId)
  const back = () => navigate(`/investments/accounts/${accountId}`)

  return (
    <Window title={t('accounts.edit')} onClose={back}>
      {account ? <AccountForm account={account} onDone={back} /> : <p>{t('accounts.notFound')}</p>}
    </Window>
  )
}

const AccountForm = ({ account, onDone }: { account: Account; onDone: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [name, setName] = useState(account.displayName)
  const rename = useRenameAccount(account.id)
  const close = useCloseAccount()
  const value = usePortfolio([account.id], datesOf('1D')).data?.performance.value
  const holdsSomething = value !== undefined && value !== null && Number(value) !== 0

  const save = (event: FormEvent) => {
    event.preventDefault()
    rename.mutate(name.trim(), { onSuccess: onDone })
  }

  return (
    <div className="grid gap-6">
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

      <section className="grid gap-2.5 border-t pt-5" aria-labelledby="close-account">
        <h3 id="close-account" className="font-semibold">
          {t('accounts.close')}
        </h3>
        <p className="text-sm text-muted-foreground">{t('accounts.closeHint')}</p>
        {holdsSomething && (
          <p className="text-sm">{t('accounts.closeHolds', { value: format.money(value) })}</p>
        )}
        <ErrorMessage error={close.error} />
        <Button variant="destructive" disabled={close.isPending} onClick={() => close.mutate(account.id, { onSuccess: onDone })}>
          {t('accounts.close')}
        </Button>
      </section>
    </div>
  )
}
