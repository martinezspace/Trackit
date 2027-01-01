import { Ellipsis, Plus, type LucideIcon } from 'lucide-react'
import { createElement, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useCategories, useCreateCategory, type Category } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { categoryName, iconOf } from '@/lib/categoryLook'

type Props = {
  value: string
  onChange: (categoryId: string) => void
  /** Money coming in, so income comes first and a new category is for income */
  inbound: boolean
}

const tile =
  'relative grid h-15.5 min-w-0 cursor-pointer content-center justify-items-center gap-1 rounded-xl border px-0.5 text-center text-[0.8125rem] leading-tight transition-colors hover:bg-accent has-checked:border-primary has-checked:bg-primary/10 has-checked:font-semibold has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary'

/** The likely categories as tiles, the others behind "More", and making one of your own. */
export const CategoryPicker = ({ value, onChange, inbound }: Props) => {
  const { t } = useTranslation()
  const categories = useCategories().data ?? []
  const { likely, others } = inOrder(categories, inbound)
  const [all, setAll] = useState(false)
  const [making, setMaking] = useState(false)
  const showsAll = all || others.some(({ id }) => id === value)

  return (
    <fieldset className="grid gap-2.5">
      <legend className="mb-2 font-semibold">{t('banking.category')}</legend>
      <div className="grid grid-cols-3 gap-2 desktop:grid-cols-4">
        {[...likely, ...(showsAll ? others : [])].map((category) => (
          <label key={category.id} className={tile}>
            <input
              type="radio"
              className="sr-only"
              name="category"
              value={category.id}
              checked={!making && category.id === value}
              onChange={() => {
                setMaking(false)
                onChange(category.id)
              }}
            />
            <Picture icon={iconOf(category.code, !category.code)} />
            <TileName>{categoryName(category, t)}</TileName>
          </label>
        ))}
        {others.length > 0 && !showsAll && (
          <button type="button" className={tile} onClick={() => setAll(true)}>
            <Picture icon={Ellipsis} />
            <TileName>{t('banking.otherCategories')}</TileName>
          </button>
        )}
        <button type="button" className={`${tile} ${making ? 'border-primary bg-primary/10' : ''}`} aria-expanded={making} onClick={() => setMaking(!making)}>
          <Picture icon={Plus} />
          <TileName>{t('banking.newCategory')}</TileName>
        </button>
      </div>
      {making && (
        <NewCategory
          inbound={inbound}
          onMade={(category) => {
            setMaking(false)
            onChange(category.id)
          }}
        />
      )}
    </fieldset>
  )
}

const Picture = ({ icon }: { icon: LucideIcon }) => createElement(icon, { size: 18, 'aria-hidden': true, className: 'text-muted-foreground' })

const TileName = ({ children }: { children: ReactNode }) => <span className="line-clamp-2 max-w-full break-words hyphens-auto">{children}</span>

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
    <div className="grid gap-2.5 rounded-xl bg-accent p-3.5">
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
        {t('banking.addCategory')}
      </Button>
    </div>
  )
}

const usual = ['GROCERIES', 'EATING_OUT', 'HOUSING', 'SHOPPING', 'HEALTH', 'TRANSPORT', 'BILLS', 'SUBSCRIPTIONS', 'ENTERTAINMENT', 'TRAVEL', 'FAMILY_FRIENDS']
const usualIncome = ['SALARY', 'REFUNDS', 'FAMILY_FRIENDS', 'INTEREST', 'OTHER_INCOME', 'OWN_TRANSFER', 'INVESTING']

/** What this kind of money usually is, with the user's own categories, and everything else */
const inOrder = (categories: Category[], inbound: boolean) => {
  const codes = inbound ? usualIncome : usual
  const own = categories.filter(({ code }) => !code).toSorted((a, b) => a.name.localeCompare(b.name))
  const likely = codes.flatMap((code) => categories.find((each) => each.code === code) ?? [])
  return {
    likely: [...likely, ...own],
    others: categories.filter(({ code }) => code && !codes.includes(code)),
  }
}
