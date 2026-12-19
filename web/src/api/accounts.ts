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
  return data.sort((a, b) => a.createdAt.localeCompare(b.createdAt))
}

const openOnly = (accounts: Account[]) => accounts.filter(({ active }) => active)

/** The user's open investment accounts, oldest first. These are the ones that can be chosen. */
export const useAccounts = () => {
  return useQuery({ queryKey: accountsKey, queryFn: fetchAccounts, select: openOnly })
}

/** Closed accounts too. Their past still counts, so pages showing a period can list them. */
export const useEveryAccount = () => {
  return useQuery({ queryKey: accountsKey, queryFn: fetchAccounts })
}

const useAccountChange = (change: (id: string) => Promise<unknown>) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: change,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: portfolioKey })
      return queryClient.invalidateQueries({ queryKey: accountsKey })
    },
  })
}

export const useCloseAccount = () =>
  useAccountChange((id) =>
    investmentsApi.POST('/api/investment-accounts/{id}/close', { params: { path: { id } } }),
  )

export const useReopenAccount = () =>
  useAccountChange((id) =>
    investmentsApi.POST('/api/investment-accounts/{id}/reopen', { params: { path: { id } } }),
  )

export const useDeleteAccount = () =>
  useAccountChange((id) => investmentsApi.DELETE('/api/investment-accounts/{id}', { params: { path: { id } } }))

export const useRenameAccount = (id: string) =>
  useAccountChange((displayName) =>
    investmentsApi.PATCH('/api/investment-accounts/{id}', { params: { path: { id } }, body: { displayName } }),
  )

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
