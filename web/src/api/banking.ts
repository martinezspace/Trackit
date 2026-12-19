import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { components } from './banking.schema'
import { bankingApi } from './client'

export type BankAccount = components['schemas']['BankAccountResponseDTO']
export type BankTransaction = components['schemas']['TransactionResponseDTO']
export type StatementImport = components['schemas']['StatementImportResponseDTO']
export type StatementIssue = components['schemas']['StatementIssueResponseDTO']

/** Everything that comes from bank-account-service, so that an import can refresh all of it. */
export const bankingKey = ['banking']

const pageSize = 50

/** The user's bank accounts, also the ones filled from statement files. */
export const useBankAccounts = () => {
  return useQuery({
    queryKey: [...bankingKey, 'accounts'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/bank-accounts')
      return data
    },
  })
}

/** The balance at the end of each day, oldest first. Empty when the account's balance isn't known. */
export const useDailyBalances = (accountId: string) => {
  return useQuery({
    queryKey: [...bankingKey, 'accounts', accountId, 'balances'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/bank-accounts/{id}/daily-balances', {
        params: { path: { id: accountId } },
      })
      return data
    },
  })
}

/** An account's transactions, newest first, a page at a time. */
export const useBankTransactions = (accountId: string) => {
  return useInfiniteQuery({
    queryKey: [...bankingKey, 'transactions', accountId],
    queryFn: async ({ pageParam }) => {
      const { data } = await bankingApi.GET('/api/transactions', {
        params: { query: { accountId, page: pageParam, size: pageSize } },
      })
      return data!
    },
    initialPageParam: 0,
    getNextPageParam: (page) => (page.last ? undefined : page.page + 1),
  })
}

/** Reads a statement while the request waits. A file that can't be read comes back as a failed import. */
export const useImportStatement = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (file: File) => {
      const form = new FormData()
      form.append('file', file)
      const { data } = await bankingApi.POST('/api/bank-imports', {
        params: { query: { format: 'ERSTE_CSV' } },
        // The generated type can't describe a file, so the form is passed through as it is
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** The rows of an import that couldn't be read or don't fit with the others. */
export const useStatementIssues = (importId: string) => {
  return useQuery({
    queryKey: [...bankingKey, 'imports', importId, 'issues'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/bank-imports/{id}/issues', { params: { path: { id: importId } } })
      return data
    },
  })
}
