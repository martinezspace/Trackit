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
