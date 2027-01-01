import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useBankTransactions, useCategories, useCreateCategory, useDeleteCategory, useRenameCategory, type Category } from '@/api/banking'
import { ActionRow } from '@/components/ActionRow'
import { ChoiceTile } from '@/components/ChoiceTile'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'

/** One of the user's own categories, a new one or the one in the address */
export const CategoryWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { categoryId } = useParams()
  const categories = useCategories()
  const close = () => navigate('/settings/categories', { preventScrollReset: true })

  return (
    <Window title={t(categoryId ? 'settings.editCategory' : 'settings.newCategory')} onClose={close}>
      {categoryId ? (
        <QueryState query={categories}>
          {(found) => {
            const category = found.find(({ id, code }) => id === categoryId && !code)
            return category ? <Edit category={category} onDone={close} /> : <p>{t('settings.noSuchCategory')}</p>
          }}
        </QueryState>
      ) : (
        <Add onDone={close} />
      )}
    </Window>
  )
}

const Name = ({ value, onChange }: { value: string; onChange: (name: string) => void }) => {
  const { t } = useTranslation()
  return (
    <Field label={t('settings.categoryName')}>
      {(ids) => <Input {...ids} maxLength={100} autoComplete="off" value={value} onChange={({ target }) => onChange(target.value)} />}
    </Field>
  )
}

const Add = ({ onDone }: { onDone: () => void }) => {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [income, setIncome] = useState(false)
  const create = useCreateCategory()
  const submit = (event: FormEvent) => {
    event.preventDefault()
    create.mutate({ name: name.trim(), income }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <Name value={name} onChange={setName} />
      <fieldset className="grid gap-2.5">
        <legend className="mb-1.5 text-sm font-semibold">{t('settings.categoryKind')}</legend>
        <ChoiceTile
          name="kind"
          checked={!income}
          onChange={() => setIncome(false)}
          title={t('settings.spendingCategory')}
          subtitle={t('settings.spendingCategoryHint')}
        />
        <ChoiceTile
          name="kind"
          checked={income}
          onChange={() => setIncome(true)}
          title={t('settings.incomeCategory')}
          subtitle={t('settings.incomeCategoryHint')}
        />
      </fieldset>
      <ErrorMessage error={create.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={!name.trim() || create.isPending}>
          {t('settings.addIt')}
        </Button>
      </WindowActions>
    </form>
  )
}

const Edit = ({ category, onDone }: { category: Category; onDone: () => void }) => {
  const { t } = useTranslation()
  const [name, setName] = useState(category.name)
  const rename = useRenameCategory()
  const remove = useDeleteCategory()
  const payments = useBankTransactions({ accountIds: [], categoryId: category.id }, 1).data?.pages[0]?.totalElements
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (name.trim() === category.name) onDone()
    else rename.mutate({ id: category.id, name: name.trim() }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <Name value={name} onChange={setName} />
      <div className="border-t">
        <ActionRow
          title={t('settings.deleteCategoryTitle')}
          hint={payments ? t('settings.deleteCategoryWith', { count: payments }) : t('settings.deleteCategoryEmpty')}
          action={
            <Button variant="destructive" disabled={remove.isPending} onClick={() => remove.mutate(category.id, { onSuccess: onDone })}>
              {t('rules.delete')}
            </Button>
          }
        />
      </div>
      <ErrorMessage error={rename.error ?? remove.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={!name.trim() || rename.isPending}>
          {t('settings.save')}
        </Button>
      </WindowActions>
    </form>
  )
}
