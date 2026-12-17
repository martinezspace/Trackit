import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { Dates } from '@/lib/period'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'

/** Anything that happened on an account. Deposits and the account's own fees have no instrument. */
export type AccountTransaction = components['schemas']['PortfolioTransactionResponseDTO']

/** The newest first. No accounts means all of them. */
export const useTransactions = (accountIds: string[], dates: Partial<Dates>) => {
  return useQuery({
    queryKey: [...portfolioKey, 'transactions', accountIds, dates],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/portfolio/transactions', {
        params: { query: { accountIds, ...dates } },
      })
      return data
    },
    placeholderData: keepPreviousData,
  })
}
