import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { useDeleteEverything } from '@/api/myData'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { forgetLogin, logOut, usesLogin } from '@/lib/login'
import { useCloseWindow } from '@/lib/useLeave'

const goes = ['goesAccounts', 'goesBanks', 'goesProfile', 'goesLogin'] as const

/** Deleting everything and the login, over Settings. It can't be undone, so a word has to be typed first. */
export const DeleteWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [typed, setTyped] = useState('')
  const remove = useDeleteEverything()
  const word = t('data.word')
  const confirmed = typed.trim().toLocaleUpperCase() === word

  const leave = () => {
    // The login is gone already, so when Cognito can't be told, forgetting it here is enough
    if (usesLogin()) return logOut().catch(forgetLogin)
    return navigate('/', { replace: true, state: { confirmation: t('data.deleted') } })
  }
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (confirmed) remove.mutate(undefined, { onSuccess: leave })
  }

  const { close } = useCloseWindow('/settings/data')

  return (
    <Window title={t('data.deleteTitle')} description={t('data.deleteText')} onClose={close}>
      <form className="grid gap-4" onSubmit={submit}>
        <ul className="grid list-disc gap-1.5 pl-5 text-soft" aria-label={t('data.goes')}>
          {goes.map((each) => (
            <li key={each}>{t(`data.${each}`)}</li>
          ))}
        </ul>
        <p className="text-sm text-muted-foreground">{t('data.backups')}</p>
        <Field label={t('data.type', { word })}>
          {(ids) => <Input {...ids} autoComplete="off" value={typed} onChange={(event) => setTyped(event.target.value)} />}
        </Field>
        <ErrorMessage error={remove.error} />
        <WindowActions onCancel={close}>
          <Button type="submit" variant="destructive" disabled={!confirmed || remove.isPending}>
            {t(remove.isPending ? 'data.deleting' : 'data.confirm')}
          </Button>
        </WindowActions>
      </form>
    </Window>
  )
}
