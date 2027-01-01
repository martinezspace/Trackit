import { Plus } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useCategories } from '@/api/banking'
import { useRules } from '@/api/rules'
import { ButtonLink } from '@/components/ButtonLink'
import { CategoryIcon } from '@/components/CategoryIcon'
import { ListRow } from '@/components/ListRow'
import { QueryState } from '@/components/QueryState'
import { categoryName } from '@/lib/categories'
import { ruleTitle, ruleWay } from './ruleText'
import { Group, SettingsTopic } from './SettingsTopic'

/** The rules that sort new transactions, and the user's own categories */
export const Categories = () => {
  const { t } = useTranslation()
  const rules = useRules()
  const categories = useCategories().data ?? []
  const own = categories.filter(({ code }) => !code).toSorted((a, b) => a.name.localeCompare(b.name))

  return (
    <SettingsTopic topic="categories">
      <Group title={t('rules.title')} action={<Add to="rules/new">{t('rules.add')}</Add>}>
        <QueryState query={rules}>
          {(found) =>
            found.length ? (
              <ul className="divide-y">
                {found.map((rule) => {
                  const category = categories.find(({ id }) => id === rule.categoryId)
                  return (
                    <ListRow
                      key={rule.id}
                      icon={<CategoryIcon code={category?.code} own />}
                      name={ruleTitle(rule, t)}
                      detail={`${categoryName(category ?? { code: null, name: rule.categoryName }, t)}, ${ruleWay(rule, t)}`}
                      aside={<span className="max-desktop:sr-only">{t('rules.payments', { count: rule.payments })}</span>}
                      value={<Edit />}
                      to={`rules/${rule.id}`}
                    />
                  )
                })}
              </ul>
            ) : (
              <p className="py-2 text-muted-foreground">{t('rules.none')}</p>
            )
          }
        </QueryState>
      </Group>
      <Group title={t('settings.ownCategories')} action={<Add to="new">{t('settings.addCategory')}</Add>}>
        {own.length ? (
          <ul className="divide-y">
            {own.map(({ id, name, type }) => (
              <ListRow
                key={id}
                icon={<CategoryIcon code={null} own />}
                name={name}
                detail={t(type === 'CREDIT' ? 'settings.incomeCategory' : 'settings.spendingCategory')}
                value={<Edit />}
                to={id}
              />
            ))}
          </ul>
        ) : (
          <p className="py-2 text-muted-foreground">{t('settings.noCategories')}</p>
        )}
      </Group>
    </SettingsTopic>
  )
}

const Edit = () => <span className="text-primary">{useTranslation().t('settings.edit')}</span>

const Add = ({ to, children }: { to: string; children: string }) => (
  <ButtonLink variant="outline" to={to} preventScrollReset>
    <Plus aria-hidden />
    {children}
  </ButtonLink>
)
