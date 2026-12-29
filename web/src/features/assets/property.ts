import { subYears } from 'date-fns'
import { useTranslation } from 'react-i18next'
import type { Property } from '@/api/assets'
import { useFormat } from '@/lib/format'
import { toDay } from '@/lib/period'

export const propertyTypes = ['FLAT', 'HOUSE', 'LAND', 'OTHER'] as const satisfies Property['type'][]

/** No property's past starts before it, as in investment-service */
export const earliestDay = '1950-01-01'

/** Whether a day is so long ago that prices have moved since */
export const isOverAYearAgo = (day: string) => day < toDay(subYears(new Date(), 1))

/** Where its value today comes from, such as "Estimate from 29 Dec 2026". */
export const useValueSource = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return ({ soldOn, values }: Property) => {
    if (soldOn) return t('assets.soldOn', { day: format.date(soldOn) })
    const newest = values[0]
    if (!newest) return t('assets.notValued')
    return t(newest.source === 'ESTIMATE' ? 'assets.estimatedOn' : 'assets.typedOn', { day: format.date(newest.date) })
  }
}
