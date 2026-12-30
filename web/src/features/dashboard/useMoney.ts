import { useAssetDays, useProperties } from '@/api/assets'
import { useBankAccounts, useBankBalances, useBankSummary } from '@/api/banking'
import type { Goal } from '@/api/goals'
import { usePortfolio } from '@/api/portfolio'
import { toNumber } from '@/lib/format'
import { lastYear, type Money } from '@/lib/goals'
import { withAssets, withBanks } from '@/lib/netWorth'

/**
 * What goals are measured with, today and over the last year, whatever period the Dashboard shows. It's only asked for
 * when there's a goal that needs it.
 */
export const useMoney = (goals: Goal[]) => {
  const { from, firstMonth, to } = lastYear()
  const growing = goals.some(({ kind }) => kind === 'NET_WORTH')
  const invested = goals.some(({ accountSource }) => accountSource === 'INVESTMENT')
  const inBank = goals.some(({ accountSource }) => accountSource === 'BANK')
  const spending = goals.some(({ kind }) => kind === 'MONTHLY_SAVINGS' || kind === 'EMERGENCY_FUND')

  const portfolio = usePortfolio([], { from, to }, undefined, growing || invested)
  const hasBanks = Boolean(useBankAccounts().data?.length)
  const banks = useBankBalances(growing ? from : inBank ? to : undefined, to)
  const hasProperty = Boolean(useProperties().data?.length)
  const property = useAssetDays(from, to, growing && hasProperty)
  const summary = useBankSummary([], firstMonth, to, spending)

  const everything =
    growing && portfolio.data
      ? withAssets(withBanks(portfolio.data, hasBanks ? banks.data : undefined), hasProperty ? property.data : undefined)
      : undefined
  const money: Money = {
    accounts: [
      ...(portfolio.data?.accounts ?? []).map(({ accountId, performance }) => ({ id: accountId, balance: toNumber(performance.value) })),
      ...(banks.data?.accounts ?? []).map(({ accountId, balance }) => ({ id: accountId, balance: toNumber(balance) })),
    ],
    netWorth: toNumber(everything?.performance.value ?? null),
    summary: summary.data,
  }
  const queries = [
    ...(growing || invested ? [portfolio] : []),
    ...(growing || inBank ? [banks] : []),
    ...(growing && hasProperty ? [property] : []),
    ...(spending ? [summary] : []),
  ]
  return {
    money,
    days: everything?.days ?? [],
    isPending: queries.some((query) => query.isPending),
    // Without an answer an account isn't gone, only unknown
    error: queries.find((query) => query.error)?.error ?? null,
  }
}
