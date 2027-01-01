import { keepPreviousData, useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { components } from './social.schema'
import { socialApi } from './client'
import { householdKey, socialKey, type HouseholdSharing } from './social'
import { useMainCurrency } from '@/lib/mainCurrency'
import type { Dates } from '@/lib/period'

export type HouseholdMoney = components['schemas']['HouseholdMoneyResponseDTO']
export type HouseholdPart = components['schemas']['HouseholdPartResponseDTO']
export type HouseholdAccount = components['schemas']['HouseholdAccountResponseDTO']
export type HouseholdCosts = components['schemas']['HouseholdCostsResponseDTO']
export type HouseholdCategory = components['schemas']['HouseholdCategoryResponseDTO']
export type HouseholdPayment = components['schemas']['HouseholdPaymentResponseDTO']
/** Whose money it is. JOINT is a bank account both people have connected, counted once. */
export type HouseholdOwner = HouseholdPart['owner']

/** The accounts both partners share, what's in them, and their worth on every day of a period */
export const useHouseholdMoney = (dates: Partial<Dates>) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...householdKey, 'money', dates, currency],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/household/money', { params: { query: { ...dates, currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** What was paid from the accounts shared with their payments, by who paid and by category */
export const useHouseholdCosts = ({ from, to }: Dates) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...householdKey, 'costs', from, to, currency],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/household/costs', { params: { query: { from, to, currency } } })
      return data!
    },
    placeholderData: keepPreviousData,
  })
}

/** What both paid up to each day of a period */
export const useHouseholdSpendingDays = (from: string, to: string) => {
  const currency = useMainCurrency()
  return useQuery({
    queryKey: [...householdKey, 'spending-days', from, to, currency],
    queryFn: async () => {
      const { data } = await socialApi.GET('/api/household/costs/days', { params: { query: { from, to, currency } } })
      return data!.days
    },
    placeholderData: keepPreviousData,
  })
}

/** Those payments one by one, the newest first, 20 at a time. A category's key narrows them to it. */
export const useHouseholdPayments = ({ from, to }: Dates, category?: string) => {
  return useInfiniteQuery({
    queryKey: [...householdKey, 'payments', from, to, category],
    queryFn: async ({ pageParam }) => {
      const { data } = await socialApi.GET('/api/household/payments', {
        params: { query: { from, to, category, page: pageParam } },
      })
      return data!
    },
    initialPageParam: 0,
    getNextPageParam: (last, pages) =>
      last.payments.length > 0 && pages.flatMap(({ payments }) => payments).length < last.total ? pages.length : undefined,
    placeholderData: keepPreviousData,
  })
}

/** Changes what the partner sees, or what someone invited will. It holds right away. */
export const useShareWithPartner = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ personId, sharing }: { personId: string; sharing: HouseholdSharing }) => {
      await socialApi.PUT('/api/household/{otherId}/sharing', { params: { path: { otherId: personId } }, body: sharing })
    },
    // Waited for, so that a switch shows its new state until the answer has it too
    onSuccess: () => queryClient.invalidateQueries({ queryKey: socialKey }),
  })
}
