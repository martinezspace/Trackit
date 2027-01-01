import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { ActionRow } from './ActionRow'
import { ErrorMessage } from './ErrorMessage'
import { Field } from './Field'
import { Button } from './ui/button'
import { Input } from './ui/input'

type Props = {
  name: string
  hint: string
  deleting: boolean
  error: Error | null
  onDelete: () => void
}

// The field appears because its button was pressed
const focus = (input: HTMLInputElement | null) => input?.focus()

/** Deleting an account can't be undone, so its name has to be typed first. */
export const DeleteAccount = ({ name, hint, deleting, error, onDelete }: Props) => {
  const { t } = useTranslation()
  const [asking, setAsking] = useState(false)
  const [typed, setTyped] = useState('')
  const confirmed = typed.trim() === name.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (confirmed) onDelete()
  }

  return (
    <ActionRow
      title={t('accounts.deleteTitle')}
      hint={hint}
      action={
        !asking && (
          <Button variant="destructive" onClick={() => setAsking(true)}>
            {t('accounts.delete')}
          </Button>
        )
      }
    >
      {asking && (
        <form className="grid gap-3" onSubmit={submit}>
          <Field label={t('accounts.deleteType', { name })}>
            {(ids) => <Input {...ids} ref={focus} autoComplete="off" value={typed} onChange={(event) => setTyped(event.target.value)} />}
          </Field>
          <ErrorMessage error={error} />
          <Button type="submit" variant="destructive" disabled={!confirmed || deleting}>
            {t('accounts.delete')}
          </Button>
        </form>
      )}
    </ActionRow>
  )
}
