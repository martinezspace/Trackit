import { Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useCategories, useDeleteCategory, useRenameCategory, type Category } from '@/api/banking'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Panel } from '@/components/Panel'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

/** The user's own categories, to rename or delete. They're made where a transaction's category is chosen. */
export const Categories = () => {
  const { t } = useTranslation()
  const own = (useCategories().data ?? []).filter(({ code }) => !code)

  return (
    <Panel title={t('settings.categories')}>
      {own.length ? (
        <ul className="-mx-3 divide-y">
          {own.map((category) => (
            <OwnCategory key={category.id} category={category} />
          ))}
        </ul>
      ) : (
        <p className="text-muted-foreground">{t('settings.noCategories')}</p>
      )}
      <p className="text-sm text-muted-foreground">{t('settings.categoriesHint')}</p>
    </Panel>
  )
}

const OwnCategory = ({ category }: { category: Category }) => {
  const { t } = useTranslation()
  const [name, setName] = useState(category.name)
  const rename = useRenameCategory()
  const remove = useDeleteCategory()
  const changed = name.trim() !== '' && name.trim() !== category.name

  return (
    <li className="grid gap-1.5 px-3 py-2.5">
      <form
        className="flex flex-wrap items-center gap-2"
        onSubmit={(event) => {
          event.preventDefault()
          if (changed) rename.mutate({ id: category.id, name: name.trim() })
        }}
      >
        <Input
          className="min-w-0 flex-1"
          maxLength={100}
          aria-label={t('settings.renameCategory', { name: category.name })}
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
        <span className="text-sm text-muted-foreground">
          {t(category.type === 'CREDIT' ? 'settings.incomeCategory' : 'settings.spendingCategory')}
        </span>
        {changed && (
          <Button type="submit" variant="outline" disabled={rename.isPending}>
            {t('settings.save')}
          </Button>
        )}
        <Button
          type="button"
          variant="ghost"
          disabled={remove.isPending}
          aria-label={t('settings.deleteCategory', { name: category.name })}
          onClick={() => remove.mutate(category.id)}
        >
          <Trash2 size={17} aria-hidden />
        </Button>
      </form>
      <ErrorMessage error={rename.error ?? remove.error} />
    </li>
  )
}
