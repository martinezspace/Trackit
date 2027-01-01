import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useMainCurrency } from '@/lib/mainCurrency'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'

type IncomeResponse = components['schemas']['IncomeResponseDTO']
/** Without an account taxed every year, tax is null, which the generated types can't say about an object */
export type Income = Omit<IncomeResponse, 'tax'> & { tax: IncomeResponse['tax'] | null }
export type Payer = components['schemas']['PayerResponseDTO']

/** What accounts brought in during one year, and the tax on it. No accounts means all of them. */
export const useIncome = (accountIds: string[], year: number) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...portfolioKey, 'income', accountIds, year, currency],
    queryFn: async (): Promise<Income> => {
      const { data } = await investmentsApi.GET('/api/portfolio/income', { params: { query: { accountIds, year, currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}
