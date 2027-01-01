import { keepPreviousData, useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { components } from './banking.schema'
import { leaveFor } from '@/lib/leave'
import type { ColumnMatch } from '@/lib/matching'
import { useMainCurrency } from '@/lib/mainCurrency'
import { bankingApi } from './client'
import { householdKey } from './social'

export type BankAccount = components['schemas']['BankAccountResponseDTO']
type Transaction = components['schemas']['TransactionResponseDTO']
/** Most pay back nothing, so repays is null, which the generated types can't say about an object */
export type BankTransaction = Omit<Transaction, 'repays'> & { repays: Transaction['repays'] | null }
export type StatementPreview = components['schemas']['StatementPreviewResponseDTO']
export type StatementImport = components['schemas']['StatementImportResponseDTO']
export type StatementAccountChoice = components['schemas']['AccountChoiceResponseDTO']
export type StatementIssue = components['schemas']['StatementIssueResponseDTO']
export type Bank = components['schemas']['BankResponseDTO']
export type BankConnection = components['schemas']['BankConnectionResponseDTO']
export type Category = components['schemas']['CategoryResponseDTO']
export type BankSummary = components['schemas']['BankSummaryResponseDTO']
export type SummaryFlow = components['schemas']['SummaryFlowResponseDTO']
export type FlowKind = SummaryFlow['kind']

/** Everything that comes from bank-account-service, so that an import can refresh all of it. */
export const bankingKey = ['banking']

const pageSize = 50

/** The user's bank accounts, also the ones filled from statement files, and closed ones. */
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

export type TransactionFilter = {
  /** None means all of them */
  accountIds: string[]
  from?: string
  to?: string
  /** Any of these */
  kind?: FlowKind[]
  categoryId?: string
  uncategorised?: boolean
  direction?: 'INBOUND' | 'OUTBOUND'
  search?: string
}

/** Transactions, newest first, a page at a time. */
export const useBankTransactions = (filter: TransactionFilter, size = pageSize) => {
  return useInfiniteQuery({
    queryKey: [...bankingKey, 'transactions', filter, size],
    queryFn: async ({ pageParam }) => {
      const { search, ...rest } = filter
      const { data } = await bankingApi.GET('/api/transactions', {
        params: { query: { ...rest, search: search?.trim() || undefined, page: pageParam, size } },
      })
      return data!
    },
    initialPageParam: 0,
    getNextPageParam: (page) => (page.last ? undefined : page.page + 1),
    placeholderData: keepPreviousData,
  })
}

export type UncategorisedGroup = components['schemas']['UncategorisedGroupResponseDTO']

/**
 * What's left without a category, in groups that remembering one choice sorts together: the same other account, or
 * the same shop or person, and money going the same way. The largest first. No accounts means all of them.
 */
export const useUncategorisedGroups = (accountIds: string[]) => {
  return useQuery({
    queryKey: [...bankingKey, 'transactions', 'uncategorised-groups', accountIds],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/transactions/uncategorised-groups', { params: { query: { accountIds } } })
      return data!
    },
  })
}

export type OtherAccount = components['schemas']['OtherAccountResponseDTO']

/** Accounts that look like the user's own but aren't in TrackOwn, the largest sums first. */
export const useOtherAccounts = () => {
  return useQuery({
    queryKey: [...bankingKey, 'other-accounts'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/other-accounts')
      return data
    },
  })
}

/** Whether one is the user's. Its payments are categorised again, and it isn't asked about any more. */
export const useAnswerOtherAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (answer: components['schemas']['OtherAccountAnswerDTO']) => {
      await bankingApi.POST('/api/other-accounts/answers', { body: answer })
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: householdKey })
      return queryClient.invalidateQueries({ queryKey: bankingKey })
    },
  })
}

export type RecurringPayments = components['schemas']['RecurringPaymentsResponseDTO']
export type RecurringPayment = components['schemas']['RecurringPaymentResponseDTO']

/** Subscriptions and bills from all accounts, the ones still paid first. */
export const useRecurringPayments = () => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...bankingKey, 'recurring', currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/recurring-payments', { params: { query: { currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** Whether payments to someone are recurring. Ones that aren't leave the list. */
export const useAnswerRecurring = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (answer: components['schemas']['RecurringAnswerDTO']) => {
      await bankingApi.POST('/api/recurring-payments/answers', { body: answer })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [...bankingKey, 'recurring'] }),
  })
}

export const useBankTransaction = (id: string) => {
  return useQuery({
    queryKey: [...bankingKey, 'transactions', id],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/transactions/{id}', { params: { path: { id } } })
      return data!
    },
  })
}

/** Every category the user can choose: the ones every user has, then their own. */
export const useCategories = () => {
  return useQuery({
    queryKey: [...bankingKey, 'categories'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/categories')
      return data
    },
    staleTime: Infinity,
  })
}

/** Income and spending per month and category, in the main currency. No accounts means all of them. */
export const useBankSummary = (accountIds: string[], from: string, to: string, enabled = true) => {
  const currency = useMainCurrency()
  return useQuery({
    enabled,
    queryKey: [...bankingKey, 'summary', accountIds, from, to, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/bank-summary', {
        params: { query: { accountIds, from, to, currency } },
      })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** What was spent up to each day of a period, counted from its first one. */
export const useSpendingDays = (accountIds: string[], from: string, to: string, enabled = true) => {
  const currency = useMainCurrency()
  return useQuery({
    enabled,
    queryKey: [...bankingKey, 'spending-days', accountIds, from, to, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/bank-summary/days', {
        params: { query: { accountIds, from, to, currency } },
      })
      return data!.days
    },
    placeholderData: keepPreviousData,
  })
}

export type BankBalances = components['schemas']['BankBalancesResponseDTO']

/** What all bank accounts held together on each day, in the main currency, for net worth. */
export const useBankBalances = (from: string | undefined, to: string | undefined) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...bankingKey, 'balances', from, to, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/bank-balances', { params: { query: { from: from!, to: to!, currency } } })
      return data!
    },
    enabled: Boolean(from && to),
    placeholderData: keepPreviousData,
  })
}

export type Repayments = components['schemas']['RepaymentsResponseDTO']

/** Who paid back a part of an expense, and who may have, in the main currency. */
export const useRepayments = (transactionId: string) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...bankingKey, 'repayments', transactionId, currency],
    queryFn: async () => {
      const { data } = await bankingApi.GET('/api/transactions/{id}/repayments', {
        params: { path: { id: transactionId }, query: { currency } },
      })
      return data!
    },
  })
}

export type SharedExpense = components['schemas']['SharedExpenseResponseDTO']

/** Expenses others seem to have paid a part of, until the user says who did, or that nobody did. */
export const useSharedExpenses = () => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...bankingKey, 'shared-expenses', currency],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/transactions/shared-expenses', { params: { query: { currency } } })
      return data
    },
  })
}

/** Every payment that pays back a part of the expense. Ones left out count by themselves again. */
export const useSaveRepayments = (transactionId: string) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (transactionIds: string[]) => {
      await bankingApi.PUT('/api/transactions/{id}/repayments', {
        params: { path: { id: transactionId } },
        body: { transactionIds },
      })
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: householdKey })
      return queryClient.invalidateQueries({ queryKey: bankingKey })
    },
  })
}

type TransactionChange = { categoryId?: string; notes?: string; rememberForMerchant?: boolean; personal?: boolean }

/**
 * A category chosen here is never changed by guesses again. Remembering it adds a rule for the other account, or for
 * the shop or person, which sorts the others like it too.
 */
export const useUpdateTransaction = (id: string) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (change: TransactionChange) => {
      const { data } = await bankingApi.PATCH('/api/transactions/{id}', { params: { path: { id } }, body: change })
      return data!
    },
    onSuccess: () => {
      // What a household sees of it may have changed too
      void queryClient.invalidateQueries({ queryKey: householdKey })
      return queryClient.invalidateQueries({ queryKey: bankingKey })
    },
  })
}

/** One of the user's own categories, for spending or for income. */
export const useCreateCategory = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ name, income }: { name: string; income: boolean }) => {
      const { data } = await bankingApi.POST('/api/categories', { body: { name, type: income ? 'CREDIT' : 'DEBIT' } })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: [...bankingKey, 'categories'] }),
  })
}

export const useRenameCategory = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, name }: { id: string; name: string }) => {
      const { data } = await bankingApi.PATCH('/api/categories/{id}', { params: { path: { id } }, body: { name } })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** Its transactions are categorised again, and its rules go. */
export const useDeleteCategory = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      await bankingApi.DELETE('/api/categories/{id}', { params: { path: { id } } })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

const accountAction = (action: 'close' | 'reopen') => (id: string) =>
  bankingApi.POST(action === 'close' ? '/api/bank-accounts/{id}/close' : '/api/bank-accounts/{id}/reopen', {
    params: { path: { id } },
  })

/** Closing hides an account from the menu, and its history still counts. */
export const useCloseBankAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: accountAction('close'),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

export const useReopenBankAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: accountAction('reopen'),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** For good, with its transactions and imported files. */
export const useDeleteBankAccount = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      await bankingApi.DELETE('/api/bank-accounts/{id}', { params: { path: { id } } })
    },
    // Not waited for, so that the window can close before the list without the account comes back
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: bankingKey })
    },
  })
}

/** Which account a file is for, only after the backend asked, because the file doesn't say */
export type StatementUpload = { file: File; accountId?: string; newAccount?: boolean }

/**
 * Reads a statement while the request waits. A file that can't be read comes back as a failed import, and one that could
 * belong to several accounts comes back with those, and nothing saved. Nor is it for a bank TrackOwn doesn't know.
 */
export const useImportStatement = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ file, ...choice }: StatementUpload) => {
      const form = new FormData()
      form.append('file', file)
      const { data } = await bankingApi.POST('/api/bank-imports', {
        params: { query: choice },
        // The generated type can't describe a file, so the form is passed through as it is
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** What a file of a bank TrackOwn doesn't know would bring, with its columns matched like this. Nothing is saved. */
export const useStatementPreview = (file: File, accountId: string | undefined, match: ColumnMatch | undefined) => {
  return useQuery({
    // Not under bankingKey, because it doesn't change with the user's data
    queryKey: ['statement-preview', accountId, file.name, file.size, file.lastModified, match],
    queryFn: async () => {
      const form = new FormData()
      form.append('file', file)
      if (match) form.append('match', JSON.stringify(match))
      const { data } = await bankingApi.POST('/api/bank-imports/preview', {
        params: { query: { accountId } },
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    placeholderData: keepPreviousData,
    retry: false,
    // Someone's file isn't kept around, and another one can have the same name
    gcTime: 0,
  })
}

export type MatchedStatement = { file: File; match: ColumnMatch; accountId?: string; accountName?: string; currency?: string }

/** Imports a file by the columns the user matched, into one of their accounts or a new one. */
export const useImportMatched = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ file, match, accountName, ...rest }: MatchedStatement) => {
      const form = new FormData()
      form.append('file', file)
      form.append('match', JSON.stringify(match))
      // In the form, because an address can end up in logs
      if (accountName) form.append('accountName', accountName)
      const { data } = await bankingApi.POST('/api/bank-imports/matched', {
        params: { query: rest as { match: string; accountId?: string; currency?: string } },
        body: form as unknown as { file: string },
        bodySerializer: (body) => body as unknown as FormData,
      })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** Banks that can be connected, in Poland for now. */
export const useBanks = () => {
  return useQuery({
    queryKey: [...bankingKey, 'banks'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/bank-connections/banks', { params: { query: { country: 'PL' } } })
      return data
    },
    // The list hardly ever changes
    staleTime: 60 * 60 * 1000,
  })
}

/** The user's connections, also ended ones. */
export const useConnections = () => {
  return useQuery({
    queryKey: [...bankingKey, 'connections'],
    queryFn: async () => {
      const { data = [] } = await bankingApi.GET('/api/bank-connections')
      return data
    },
  })
}

/** Asks for the bank's address and goes there. The bank sends the user back to /banking/connected. */
export const useConnectBank = () => {
  return useMutation({
    mutationFn: async (bankName: string) => {
      const { data } = await bankingApi.POST('/api/bank-connections', { body: { bankName, country: 'PL' } })
      return data!
    },
    onSuccess: ({ url }) => leaveFor(url),
  })
}

// React runs effects twice while developing, and the bank's answer can be used only once
const finishing = new Map<string, Promise<BankConnection>>()

/** Hands what the bank sent back to the backend, which also fetches the history. */
export const finishConnecting = (answer: { state: string; code: string | null; error: string | null }) => {
  const started =
    finishing.get(answer.state) ??
    bankingApi.POST('/api/bank-connections/finish', { body: answer }).then(({ data }) => data!)
  finishing.set(answer.state, started)
  return started
}

export const useSyncConnection = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      const { data } = await bankingApi.POST('/api/bank-connections/{id}/sync', { params: { path: { id } } })
      return data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** Ends the consent. The accounts and their history stay. */
export const useDisconnect = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (id: string) => {
      await bankingApi.DELETE('/api/bank-connections/{id}', { params: { path: { id } } })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: bankingKey }),
  })
}

/** An empty name goes back to the one the bank or the file gave. */
export const useRenameBankAccount = (id: string) => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (displayName: string) => {
      const { data } = await bankingApi.PATCH('/api/bank-accounts/{id}', {
        params: { path: { id } },
        body: { displayName },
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
