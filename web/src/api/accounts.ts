import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { investmentsApi } from './client'
import type { components } from './investments.schema'
import { portfolioKey } from './portfolio'

export type Account = components['schemas']['InvestmentAccountResponseDTO']
export type AccountType = Account['accountType']
export type NewAccount = components['schemas']['InvestmentAccountCreateDTO']

const accountsKey = ['investment-accounts']

const fetchAccounts = async (): Promise<Account[]> => {
  const { data = [] } = await investmentsApi.GET('/api/investment-accounts')
  return data.filter((account) => account.active).sort((a, b) => a.createdAt.localeCompare(b.createdAt))
}

/** The user's open investment accounts, oldest first. */
export const useAccounts = () => {
  return useQuery({ queryKey: accountsKey, queryFn: fetchAccounts })
}

export const useCreateAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (account: NewAccount) => {
      const { data } = await investmentsApi.POST('/api/investment-accounts', { body: account })
      return data!
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: portfolioKey })
      return queryClient.invalidateQueries({ queryKey: accountsKey })
    },
  })
}
