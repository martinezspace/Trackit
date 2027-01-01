import { keepPreviousData, useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { bankingKey } from './banking'
import type { components } from './banking.schema'
import { bankingApi } from './client'
import { householdKey } from './social'

/** A rule puts transactions it fits in a category by itself. The first that fits wins. */
export type Rule = components['schemas']['TransactionRuleResponseDTO']
export type RuleField = Rule['matchField']
export type RulePreview = components['schemas']['RulePreviewResponseDTO']

export type RuleDraft = {
  /** Missing for a new one */
  id?: string
  name: string
  field: RuleField
  pattern: string
  /** Missing when it's for money going either way */
  direction?: 'INBOUND' | 'OUTBOUND'
  categoryId: string
}

const rulesKey = [...bankingKey, 'rules']

/** The user's rules in the order they're tried, each with how many transactions it sorts now */
export const useRules = () => {
  return useQuery({
    queryKey: rulesKey,
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/transaction-rules')
      return data
    },
  })
}

/** What the draft would do to the transactions there are, without saving it. Nothing is asked until it says something. */
export const useRulePreview = ({ id, field, pattern, direction, categoryId }: Omit<RuleDraft, 'name'>) => {
  const matchPattern = pattern.trim()
  return useQuery({
    queryKey: [...rulesKey, 'preview', id, field, matchPattern, direction, categoryId],
    queryFn: async () => {
      const { data } = await bankingApi.POST('/api/transaction-rules/preview', {
        body: { ruleId: id, matchField: field, matchPattern, direction, categoryId },
      })
      return data!
    },
    enabled: matchPattern !== '' && categoryId !== '',
    placeholderData: keepPreviousData,
  })
}

// Every rule changes categories, and with them the budget and what a household sees
const afterRules = (queryClient: QueryClient) => {
  void queryClient.invalidateQueries({ queryKey: householdKey })
  return queryClient.invalidateQueries({ queryKey: bankingKey })
}

export const useSaveRule = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, name, field, pattern, direction, categoryId }: RuleDraft) => {
      const body = { name, matchField: field, matchPattern: pattern.trim(), direction, categoryId }
      if (id) {
        await bankingApi.PATCH('/api/transaction-rules/{id}', { params: { path: { id } }, body: { ...body, eitherDirection: !direction } })
      } else await bankingApi.POST('/api/transaction-rules', { body })
    },
    onSuccess: () => afterRules(queryClient),
  })
}

export const useDeleteRule = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      await bankingApi.DELETE('/api/transaction-rules/{id}', { params: { path: { id } } })
    },
    onSuccess: () => afterRules(queryClient),
  })
}
