import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { components as banking } from './banking.schema'
import { bankingKey } from './banking'
import { bankingApi, socialApi } from './client'
import { householdKey } from './social'
import type { components as social } from './social.schema'
import { useMainCurrency } from '@/lib/mainCurrency'

export type Budget = banking['schemas']['BudgetResponseDTO']
export type BudgetChange = banking['schemas']['BudgetUpdateDTO']
export type HouseholdBudget = social['schemas']['HouseholdBudgetResponseDTO']
export type HouseholdBudgetChange = social['schemas']['HouseholdBudgetUpdateDTO']

/** The user's limits, for the period that day is in, or today's. */
export const useBudget = (on?: string) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...bankingKey, 'budget', on, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/budget', { params: { query: { on, currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** Replaces the period and every limit. */
export const useSaveBudget = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (budget: BudgetChange) => {
      await bankingApi.PUT('/api/budget', { body: budget })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [...bankingKey, 'budget'] }),
  })
}

/** The limits the user and their partner set together. Its currency is its own, whatever the main one is. */
export const useHouseholdBudget = (on?: string, enabled = true) => {
  const currency = useMainCurrency()
  return useQuery({
    enabled,
    queryKey: [...householdKey, 'budget', on, currency],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/household/budget', { params: { query: { on, currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

export const useSaveHouseholdBudget = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (budget: HouseholdBudgetChange) => {
      await socialApi.PUT('/api/household/budget', { body: budget })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [...householdKey, 'budget'] }),
  })
}
