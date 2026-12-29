import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'
import { householdKey } from './social'

/** A series of treasury bonds sold in one month, such as EDO1236. */
export type BondOffer = components['schemas']['BondOfferResponseDTO']
/** Bonds of one series bought together. */
export type BondPurchase = components['schemas']['BondPurchaseResponseDTO']
export type NewBonds = components['schemas']['BondPurchaseCreateDTO']

// Under the portfolio's key, so that whatever changes the portfolio refreshes these too
const bondsKey = [...portfolioKey, 'bonds']

/** What was sold in the month of a day, which is written as yyyy-MM-dd. Nothing is asked without one. */
export const useBondOffer = (boughtOn: string) => {
  return useQuery({
    queryKey: ['bond-offer', boughtOn],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/bonds/offer', { params: { query: { boughtOn } } })
      return data
    },
    enabled: boughtOn !== '',
    retry: false,
  })
}

/** The newest first */
export const useBonds = (accountId: string) => {
  return useQuery({
    queryKey: [...bondsKey, accountId],
    queryFn: async () => {
      const { data = [] } = await investmentsApi.GET('/api/bonds', { params: { query: { accountId } } })
      return data
    },
  })
}

const useBondChange = <T>(change: (request: T) => Promise<unknown>) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: change,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: householdKey })
      return queryClient.invalidateQueries({ queryKey: portfolioKey })
    },
  })
}

export const useBuyBonds = () => useBondChange((body: NewBonds) => investmentsApi.POST('/api/bonds', { body }))

export const useRedeemBonds = (id: string) =>
  useBondChange((body: { date: string; quantity: number }) =>
    investmentsApi.POST('/api/bonds/{id}/redemptions', { params: { path: { id } }, body }),
  )

export const useRemoveBonds = () =>
  useBondChange((id: string) => investmentsApi.DELETE('/api/bonds/{id}', { params: { path: { id } } }))
