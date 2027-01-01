import { Tags } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { useCategories, type Category } from '@/api/banking'
import { useDeleteRule, useRulePreview, useRules, useSaveRule, type Rule, type RuleField, type RulePreview } from '@/api/rules'
import { ActionRow } from '@/components/ActionRow'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Hint } from '@/components/Hint'
import { ListRow } from '@/components/ListRow'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOptGroup, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { categoryName, transactionTitle } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { useLater } from '@/lib/useLater'

/** Adds a rule, or changes the one in the address, and says what it would do before it's saved. */
export const RuleWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { ruleId } = useParams()
  const rules = useRules()
  const categories = useCategories()
  const close = () => navigate('/settings/categories', { preventScrollReset: true })

  return (
    <Window title={t(ruleId ? 'rules.edit' : 'rules.add')} onClose={close}>
      <QueryState query={rules}>
        {(found) => {
          const rule = found.find(({ id }) => id === ruleId)
          if (ruleId && !rule) return <p>{t('rules.notFound')}</p>
          return <QueryState query={categories}>{(loaded) => <Form rule={rule} categories={loaded} onDone={close} />}</QueryState>
        }}
      </QueryState>
    </Window>
  )
}

const usualFields: RuleField[] = ['BOTH', 'PAYEE', 'ACCOUNT']
type Direction = 'EITHER' | 'INBOUND' | 'OUTBOUND'

type FormProps = { rule?: Rule; categories: Category[]; onDone: () => void }

const Form = ({ rule, categories, onDone }: FormProps) => {
  const { t } = useTranslation()
  const [field, setField] = useState<RuleField>(rule?.matchField ?? 'BOTH')
  const [pattern, setPattern] = useState(rule?.matchPattern ?? '')
  const [direction, setDirection] = useState<Direction>((rule?.direction as Direction | null | undefined) ?? 'EITHER')
  const [categoryId, setCategoryId] = useState(rule?.categoryId ?? '')
  const save = useSaveRule()

  // The other two are offered only while the rule has one of them
  const fields = rule && !usualFields.includes(rule.matchField) ? [...usualFields, rule.matchField] : usualFields
  const draft = { id: rule?.id, field, pattern, direction: direction === 'EITHER' ? undefined : direction, categoryId }
  const later = useLater(pattern)
  const preview = useRulePreview({ ...draft, pattern: later })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const end = pattern.replace(/\D/g, '').slice(-4)
    // An account is known by the name it got when it was remembered, as its number says nothing
    const name = field === 'ACCOUNT' ? (rule?.matchField === 'ACCOUNT' && rule.matchPattern === pattern.trim() ? rule.name : t('rules.accountName', { end })) : pattern.trim()
    save.mutate({ ...draft, name }, { onSuccess: onDone })
  }

  return (
    <form className="grid gap-4" onSubmit={submit}>
      <div className="grid gap-4 desktop:grid-cols-2">
        <Field label={t('rules.field')}>
          {(ids) => (
            <NativeSelect {...ids} className="w-full" value={field} onChange={({ target }) => setField(target.value as RuleField)}>
              {fields.map((each) => (
                <NativeSelectOption key={each} value={each}>
                  {t(`rules.fields.${each}`)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
        <Field label={t(field === 'ACCOUNT' ? 'rules.number' : 'rules.says')}>
          {(ids) => <Input {...ids} maxLength={255} autoComplete="off" value={pattern} onChange={({ target }) => setPattern(target.value)} />}
        </Field>
        <Field label={t('rules.money')}>
          {(ids) => (
            <NativeSelect {...ids} className="w-full" value={direction} onChange={({ target }) => setDirection(target.value as Direction)}>
              {(['EITHER', 'OUTBOUND', 'INBOUND'] as const).map((each) => (
                <NativeSelectOption key={each} value={each}>
                  {t(`rules.directions.${each}`)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
        <Field label={t('banking.category')}>
          {(ids) => <CategorySelect {...ids} categories={categories} value={categoryId} onChange={setCategoryId} />}
        </Field>
      </div>
      {pattern.trim() && categoryId && preview.data && (
        <Preview preview={preview.data} category={categoryName(categories.find(({ id }) => id === categoryId), t)} />
      )}
      {rule && <Delete rule={rule} onDone={onDone} />}
      <ErrorMessage error={save.error ?? preview.error} />
      <WindowActions onCancel={onDone}>
        <Button type="submit" disabled={!pattern.trim() || !categoryId || save.isPending}>
          {t(rule ? 'rules.save' : 'rules.addIt')}
        </Button>
      </WindowActions>
    </form>
  )
}

type SelectProps = { id: string; categories: Category[]; value: string; onChange: (id: string) => void }

const CategorySelect = ({ categories, value, onChange, ...ids }: SelectProps) => {
  const { t } = useTranslation()
  const groups = [
    { name: t('settings.ownCategories'), of: categories.filter(({ code }) => !code) },
    { name: t('settings.spendingCategory'), of: categories.filter(({ code, type }) => code && type === 'DEBIT') },
    { name: t('settings.incomeCategory'), of: categories.filter(({ code, type }) => code && type === 'CREDIT') },
    { name: t('rules.neither'), of: categories.filter(({ code, type }) => code && type !== 'DEBIT' && type !== 'CREDIT') },
  ]
  return (
    <NativeSelect {...ids} className="w-full" value={value} onChange={({ target }) => onChange(target.value)}>
      <NativeSelectOption value="" disabled>
        {t('rules.chooseCategory')}
      </NativeSelectOption>
      {groups.map(
        ({ name, of }) =>
          of.length > 0 && (
            <NativeSelectOptGroup key={name} label={name}>
              {of.map((category) => (
                <NativeSelectOption key={category.id} value={category.id}>
                  {categoryName(category, t)}
                </NativeSelectOption>
              ))}
            </NativeSelectOptGroup>
          ),
      )}
    </NativeSelect>
  )
}

/** What it does to the transactions there are, and the newest of them on request */
const Preview = ({ preview: { fits, already, changes, kept, newest }, category }: { preview: RulePreview; category: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [shown, setShown] = useState(false)
  if (!fits) return <Hint icon={Tags} title={t('rules.nothingFits')}>{t('rules.nothingFitsHint')}</Hint>

  return (
    <div className="grid gap-2" aria-live="polite">
      <Hint icon={Tags} title={t('rules.fits', { count: fits })}>
        {[
          already > 0 && t('rules.already', { count: already, category }),
          changes > 0 && t('rules.changes', { count: changes }),
          kept > 0 && t('rules.kept', { count: kept }),
        ]
          .filter(Boolean)
          .join(' ')}
      </Hint>
      {shown ? (
        <ul className="divide-y" aria-label={t('rules.newest')}>
          {newest.map((transaction) => (
            <ListRow
              key={transaction.id}
              tight
              name={transactionTitle(transaction) || t('banking.transaction')}
              aside={format.date(transaction.bookingDate)}
              value={format.change(transaction.direction === 'INBOUND' ? transaction.amount : `-${transaction.amount}`)}
            />
          ))}
        </ul>
      ) : (
        <Button variant="plain" className="-ml-4 justify-self-start" onClick={() => setShown(true)}>
          {t('rules.see')}
        </Button>
      )}
    </div>
  )
}

const Delete = ({ rule, onDone }: { rule: Rule; onDone: () => void }) => {
  const { t } = useTranslation()
  const remove = useDeleteRule()
  return (
    <div className="border-t">
      <ActionRow
        title={t('rules.deleteTitle')}
        hint={t('rules.deleteHint')}
        action={
          <Button variant="destructive" disabled={remove.isPending} onClick={() => remove.mutate(rule.id, { onSuccess: onDone })}>
            {t('rules.delete')}
          </Button>
        }
      >
        {remove.isError && <ErrorMessage error={remove.error} />}
      </ActionRow>
    </div>
  )
}
