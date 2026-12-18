import type { Performance } from '@/api/portfolio'
import { storedFlag } from './storedFlag'

// Without them it's how the price did, which is what most people compare with
const dividendsCounted = storedFlag('dividendsInReturns', false)

export const setDividendsInReturns = dividendsCounted.set

export const useDividendsInReturns = dividendsCounted.use

type Returns = Pick<Performance, 'returnPct' | 'priceReturnPct'>

export const returnOf = (performance: Returns, withDividends: boolean) =>
  withDividends ? performance.returnPct : performance.priceReturnPct

/** Picks the return the user asked for in Settings: of the price alone, or with dividends. */
export const useReturnOf = () => {
  const withDividends = useDividendsInReturns()
  return (performance: Returns) => returnOf(performance, withDividends)
}

const dayLength = 24 * 60 * 60 * 1000

/**
 * A return over the days since `from` until `to`, spread evenly over each year (CAGR, or XIRR for a money-weighted one).
 * Only for a year or more: stretching a few months' gain to a year says little.
 */
export const perYear = (pct: string | null, from: string | null, to: string): string | null => {
  if (pct === null || from === null) return null
  const days = (Date.parse(to) - Date.parse(from)) / dayLength
  if (days < 365) return null
  return ((Math.pow(1 + Number(pct) / 100, 365 / days) - 1) * 100).toFixed(2)
}
