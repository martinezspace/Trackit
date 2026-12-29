import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useMainCurrency } from '@/lib/mainCurrency'
import { datesOf, type Dates } from '@/lib/period'
import { investmentsApi } from './client'
import type { InstrumentType } from './instruments'
import type { components } from './investments.schema'

type PortfolioResponse = components['schemas']['PortfolioResponseDTO']
/** Without an OKI among the accounts, oki is null, which the generated types can't say about an object */
export type Portfolio = Omit<PortfolioResponse, 'oki'> & { oki: PortfolioResponse['oki'] | null }
export type PortfolioAccount = components['schemas']['PortfolioAccountResponseDTO']
export type Holding = components['schemas']['PortfolioHoldingResponseDTO']
export type Performance = components['schemas']['PerformanceResponseDTO']

export const portfolioKey = ['portfolio']

/**
 * Value and earnings of accounts over a period, in the main currency. No accounts means all of them. With a kind, only what's of
 * that kind and held at the end, without cash. Nothing is asked while enabled is false.
 */
export const usePortfolio = (accountIds: string[], dates: Partial<Dates>, kind?: InstrumentType, enabled = true) => {
  const currency = useMainCurrency()
  return useQuery({
    enabled,
    queryKey: [...portfolioKey, accountIds, dates, kind, currency],
    queryFn: async () => {
      const { data } = await investmentsApi.GET('/api/portfolio', {
        params: { query: { accountIds, ...dates, kind, currency } },
      })
      return data!
    },
    // The earlier numbers stay until the new ones arrive
    placeholderData: keepPreviousData,
    // Amounts are unknown until a running import is done
    refetchInterval: ({ state }) => (state.data?.accounts.some(({ importing }) => importing) ? 2000 : false),
  })
}

/** Whether an account has neither shares nor cash left. False until that's known. */
export const useIsEmpty = (accountId: string) => {
  const account = usePortfolio([accountId], datesOf('1D')).data?.accounts.find((each) => each.accountId === accountId)
  if (!account || account.importing || account.performance.value === null || account.cash === null) return false
  return account.holdings.length === 0 && Number(account.performance.value) === 0 && Number(account.cash) === 0
}
