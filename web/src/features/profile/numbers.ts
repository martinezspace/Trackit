import { useTranslation } from 'react-i18next'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts, useBankBalances, useBankSummary } from '@/api/banking'
import { usePortfolio } from '@/api/portfolio'
import type { SharedAccount } from '@/api/social'
import { publicNameOf } from '@/lib/accountNames'
import { usePeriod } from '@/lib/choices'
import { bankChange, changeOf, today, withBanks } from '@/lib/netWorth'
import { datesOf } from '@/lib/period'
import type { useReturnOf } from '@/lib/returns'
import { totalsOf } from '@/lib/savings'

/** An instrument, or the cash when the id is null, as a share of its account from 0 to 1 */
export type Holding = { id: string | null; name: string; ticker: string | null; share: number }

export type Returns = Parameters<ReturnType<typeof useReturnOf>>[0]

/** One investment account on a profile */
export type AccountPanel = {
  id: string
  /** What followers call it */
  publicName: string
  /** The user's own name for it, only on their own profile */
  ownName?: string
  /** Whether followers see it */
  shared: boolean
  performance: Returns | null
  /** Biggest first. Null when unknown, as while it's importing. */
  holdings: Holding[] | null
}

type Portfolio = NonNullable<ReturnType<typeof usePortfolio>['data']>

/**
 * The numbers on the profile for the chosen period, worked out as on the Dashboard and the Banking page. Net worth and
 * savings are of every account, the return of the shared investment accounts together, and each open investment
 * account has its own panel, the shared ones first. Null where it can't be known. Only the user's own: what followers
 * see comes from social-service, worked out the same way.
 */
export const useProfileNumbers = (shared: SharedAccount[]) => {
  const { t } = useTranslation()
  const { period } = usePeriod()
  const dates = datesOf(period)
  const portfolio = usePortfolio([], dates)
  const open = useAccounts().data ?? []
  // A closed account isn't shown to followers even while it's shared
  const sharedOpen = shared.filter(({ accountId }) => open.some(({ id }) => id === accountId))
  const sharedIds = sharedOpen.map(({ accountId }) => accountId)
  const together = usePortfolio(sharedIds, dates, undefined, sharedIds.length > 0)
  const days = portfolio.data?.days ?? []
  const from = days[0]?.date ?? dates.from ?? today()
  const to = days.at(-1)?.date ?? dates.to ?? today()
  const bankAccounts = useBankAccounts().data ?? []
  const balances = useBankBalances(from, to)
  const summary = useBankSummary([], from, to, bankAccounts.length > 0)

  const netWorth = portfolio.data && withBanks(portfolio.data, bankAccounts.length ? balances.data : undefined)
  const savings = summary.data ? totalsOf(summary.data.flows) : undefined

  const ordered = [
    ...sharedOpen.map(({ accountId, publicName }) => ({
      account: open.find(({ id }) => id === accountId)!,
      publicName,
      shared: true,
    })),
    ...open
      .filter(({ id }) => !sharedIds.includes(id))
      .map((account) => ({ account, publicName: null, shared: false })),
  ]
  const accounts: AccountPanel[] = portfolio.data
    ? ordered.map(({ account, publicName, shared }) => {
        const found = portfolio.data.accounts.find(({ accountId }) => accountId === account.id)
        return {
          id: account.id,
          publicName: publicNameOf(t, {
            accountType: account.accountType,
            broker: account.brokerName,
            accountName: publicName,
          }),
          ownName: account.displayName,
          shared,
          performance: found?.performance ?? null,
          holdings: !found ? [] : found.importing ? null : holdingsOf([found]),
        }
      })
    : []

  return {
    loading: portfolio.isPending || (sharedIds.length > 0 && together.isPending),
    error: portfolio.error,
    days,
    to,
    performance: sharedIds.length ? (together.data?.performance ?? null) : null,
    netWorth: netWorth?.performance.value ?? null,
    netWorthGrowth: netWorth ? changeOf(netWorth.performance, bankChange(netWorth)).pct : null,
    savingsRate: savings?.rate ?? null,
    amountSaved: savings?.saved ?? null,
    accounts,
  }
}

/**
 * Each instrument, and the cash, as a share of what the accounts hold, the same instrument in different accounts
 * together. Biggest first. social-service's ProfileNumbers works it out the same way for followers.
 */
const holdingsOf = (accounts: Portfolio['accounts']): Holding[] => {
  const values = new Map<string | null, { name: string; ticker: string | null; value: number }>()
  for (const holding of accounts.flatMap(({ holdings }) => holdings)) {
    if (holding.performance.value === null) continue
    const sum = values.get(holding.instrumentId)
    values.set(holding.instrumentId, {
      name: holding.name,
      ticker: holding.ticker,
      value: (sum?.value ?? 0) + Number(holding.performance.value),
    })
  }
  const cash = accounts.reduce((sum, { cash }) => sum + Math.max(Number(cash ?? 0), 0), 0)
  if (cash > 0) values.set(null, { name: '', ticker: null, value: cash })
  const total = [...values.values()].reduce((sum, { value }) => sum + value, 0)
  if (total <= 0) return []
  return [...values.entries()]
    .map(([id, { name, ticker, value }]) => ({ id, name, ticker, share: value / total }))
    .toSorted((a, b) => b.share - a.share)
}
