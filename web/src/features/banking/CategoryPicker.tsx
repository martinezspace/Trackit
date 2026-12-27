import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useCategories, useCreateCategory, type Category } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { NativeSelect, NativeSelectOptGroup, NativeSelectOption } from '@/components/ui/native-select'
import { categoryName } from './categories'

type Props = {
  value: string
  onChange: (categoryId: string) => void
  /** Money coming in, so income comes first and a new category is for income */
  inbound: boolean
  /** Shown while the transaction has none */
  allowNone: boolean
}

const newCategory = 'new'

/** Every category to choose from, and making one of your own. */
export const CategoryPicker = ({ value, onChange, inbound, allowNone }: Props) => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  const [making, setMaking] = useState(false)

  return (
    <div className="grid gap-2.5">
      <Field label={t('banking.category')}>
        {(ids) => (
          <NativeSelect
            {...ids}
            className="w-full"
            value={making ? newCategory : value}
            onChange={(event) => {
              if (event.target.value === newCategory) setMaking(true)
              else {
                setMaking(false)
                onChange(event.target.value)
              }
            }}
          >
            {allowNone && <NativeSelectOption value="">{t('categories.none')}</NativeSelectOption>}
            {groups(categories, inbound).map(({ name, members }) => (
              <NativeSelectOptGroup key={name} label={t(name)}>
                {members.map((category) => (
                  <NativeSelectOption key={category.id} value={category.id}>
                    {categoryName(category, t)}
                  </NativeSelectOption>
                ))}
              </NativeSelectOptGroup>
            ))}
            <NativeSelectOption value={newCategory}>{t('banking.newCategory')}</NativeSelectOption>
          </NativeSelect>
        )}
      </Field>
      {making && (
        <NewCategory
          inbound={inbound}
          onMade={(category) => {
            setMaking(false)
            onChange(category.id)
          }}
        />
      )}
    </div>
  )
}

const NewCategory = ({ inbound, onMade }: { inbound: boolean; onMade: (category: Category) => void }) => {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [income, setIncome] = useState(inbound)
  const create = useCreateCategory()

  const save = (event: { preventDefault: () => void; stopPropagation: () => void }) => {
    event.preventDefault()
    event.stopPropagation()
    if (name.trim()) create.mutate({ name: name.trim(), income }, { onSuccess: onMade })
  }

  // Not a form of its own, because it sits inside the transaction's form
  return (
    <div className="grid gap-2.5 rounded-lg bg-accent p-3">
      <Field label={t('banking.newCategoryName')}>
        {(ids) => (
          <Input
            {...ids}
            maxLength={100}
            value={name}
            onChange={(event) => setName(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter') save(event)
            }}
          />
        )}
      </Field>
      <label className="flex min-h-11 cursor-pointer items-center gap-3">
        <input type="checkbox" className="size-4.5 accent-primary" checked={income} onChange={(event) => setIncome(event.target.checked)} />
        <span>{t('banking.newCategoryIncome')}</span>
      </label>
      <ErrorMessage error={create.error} />
      <Button type="button" variant="outline" className="justify-self-start" disabled={!name.trim() || create.isPending} onClick={save}>
        <Plus size={16} aria-hidden />
        {t('banking.addCategory')}
      </Button>
    </div>
  )
}

type Group = { name: 'banking.spending' | 'banking.income' | 'banking.moving' | 'banking.yours'; members: Category[] }

// The likely side first: money coming in is usually income. Moving money comes last, then the user's own.
const groups = (categories: Category[], inbound: boolean): Group[] => {
  const moving = ['INVESTING', 'OWN_TRANSFER']
  const system = categories.filter(({ code }) => code)
  // Family and friends can be either, so it's on the side the money goes
  const likely = inbound ? 'CREDIT' : 'DEBIT'
  const ofType = (side: string) =>
    system.filter(
      ({ code, type }) => !moving.includes(code ?? '') && (type === side || (type === 'BOTH' && side === likely)),
    )
  const spending: Group = { name: 'banking.spending', members: ofType('DEBIT') }
  const income: Group = { name: 'banking.income', members: ofType('CREDIT') }
  const both: Group = { name: 'banking.moving', members: system.filter(({ code }) => moving.includes(code ?? '')) }
  const yours: Group = {
    name: 'banking.yours',
    members: categories.filter(({ code }) => !code).toSorted((a, b) => a.name.localeCompare(b.name)),
  }
  return [yours, ...(inbound ? [income, spending] : [spending, income]), both].filter(({ members }) => members.length)
}
