import type { HouseholdAccount, HouseholdPart } from '@/api/household'

type Amount = string | null

/** One unknown amount makes the sum unknown. Never treat it as 0. */
export const sumOf = (amounts: Amount[]): Amount =>
  amounts.some((amount) => amount === null) ? null : String(amounts.reduce((all, amount) => all + Number(amount), 0))

/** The parts that share something here: all of it for net worth, or only the investments */
export const partsWith = (parts: HouseholdPart[], investmentsOnly: boolean): HouseholdPart[] =>
  parts
    .map((part) => ({
      ...part,
      accounts: part.accounts.filter(({ bank }) => !investmentsOnly || !bank),
      days: investmentsOnly ? part.days.map((day) => ({ ...day, banks: '0' })) : part.days,
    }))
    .filter(({ accounts }) => accounts.length > 0)

export const daysOf = (parts: HouseholdPart[]) =>
  (parts[0]?.days ?? []).map(({ date }, index) => {
    const days = parts.map((part) => part.days[index]!)
    return {
      date,
      value: sumOf(days.flatMap(({ investments, banks }) => [investments, banks])),
      withoutEarnings: sumOf(days.flatMap(({ withoutEarnings, banks }) => [withoutEarnings, banks])),
    }
  })

export type CombinedHolding = { id: string | null; name: string; ticker: string | null; value: Amount; earned: Amount }

/** What the accounts hold together, the same share in several of them once, with the cash last. The biggest first. */
export const combinedHoldings = (accounts: HouseholdAccount[]): CombinedHolding[] => {
  const found = new Map<string, CombinedHolding>()
  for (const { instrumentId, name, ticker, value, earned } of accounts.flatMap(({ holdings }) => holdings)) {
    const before = found.get(instrumentId)
    found.set(instrumentId, {
      id: instrumentId,
      name,
      ticker,
      value: before ? sumOf([before.value, value]) : value,
      earned: before ? sumOf([before.earned, earned]) : earned,
    })
  }
  const cash = sumOf(accounts.filter(({ bank }) => !bank).map((account) => account.cash))
  return [
    ...[...found.values()].toSorted((a, b) => Number(b.value ?? 0) - Number(a.value ?? 0)),
    ...(Number(cash ?? 0) === 0 ? [] : [{ id: null, name: '', ticker: null, value: cash, earned: null }]),
  ]
}
