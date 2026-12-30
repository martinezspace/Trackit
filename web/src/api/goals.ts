import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { components } from './banking.schema'
import { bankingKey } from './banking'
import { bankingApi } from './client'
import { useMainCurrency } from '@/lib/mainCurrency'

export type Goal = components['schemas']['GoalResponseDTO']
export type GoalKind = Goal['kind']
export type GoalChange = components['schemas']['GoalRequestDTO']

const goalsKey = [...bankingKey, 'goals']

/** What the user saves for, in the order it was added. How far along each is comes from lib/goals.ts. */
export const useGoals = () => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...goalsKey, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/goals', { params: { query: { currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** Adds a goal, or changes the one with this id. */
export const useSaveGoal = (id?: string) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (goal: GoalChange) => {
      if (id) await bankingApi.PUT('/api/goals/{id}', { params: { path: { id } }, body: goal })
      else await bankingApi.POST('/api/goals', { body: goal })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: goalsKey }),
  })
}

export const useRemoveGoal = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      await bankingApi.DELETE('/api/goals/{id}', { params: { path: { id } } })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: goalsKey }),
  })
}
