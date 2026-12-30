import type { TFunction } from 'i18next'
import type { Category } from '@/api/banking'

/** The categories every user has are named in the user's language, the user's own as they wrote them. */
export const categoryName = (category: Pick<Category, 'code' | 'name'> | undefined, t: TFunction) => {
  if (!category) return t('categories.none')
  return category.code ? t(`categories.${category.code}` as 'categories.none') : category.name
}
