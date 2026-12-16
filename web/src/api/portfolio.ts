import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { Dates } from '@/lib/period'
import { investmentsApi } from './client'
import type { components } from './investments.schema'

export type Portfolio = components['schemas']['PortfolioResponseDTO']
export type PortfolioAccount = components['schemas']['PortfolioAccountResponseDTO']
export type Holding = components['schemas']['PortfolioHoldingResponseDTO']
export type Performance = components['schemas']['PerformanceResponseDTO']

export const portfolioKey = ['portfolio']

/** Value and earnings of accounts over a period, in PLN. No accounts means all of them. */
export const usePortfolio = (accountIds: string[], dates: Partial<Dates>) => {
  return useQuery({
    queryKey: [...portfolioKey, accountIds, dates],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/portfolio', { params: { query: { accountIds, ...dates } } })
      return data!
    },
    // The earlier numbers stay until the new ones arrive
    placeholderData: keepPreviousData,
    // Amounts are unknown until a running import is done
    refetchInterval: ({ state }) => (state.data?.accounts.some(({ importing }) => importing) ? 2000 : false),
  })
}
