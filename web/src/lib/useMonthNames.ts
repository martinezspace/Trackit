import { useTranslation } from 'react-i18next'
import { thisMonth, type Month } from './bankPeriod'

type Number = 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12

/** A month in words: "December", or "in December", which in Polish has other endings. With its year when it isn't this one. */
export const useMonthNames = () => {
  const { t } = useTranslation()
  const yearOf = (month: Month) => (month.slice(0, 4) === thisMonth().slice(0, 4) ? '' : ` ${month.slice(0, 4)}`)
  const numberOf = (month: Month) => Number(month.slice(5, 7)) as Number
  return {
    monthName: (month: Month) => t(`months.name.${numberOf(month)}`) + yearOf(month),
    inMonth: (month: Month) => t(`months.in.${numberOf(month)}`) + yearOf(month),
  }
}
