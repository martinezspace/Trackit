import type { Performance } from '@/api/portfolio'
import { storedFlag } from './storedFlag'

// Without them it's how the price did, which is what most people compare with
const dividendsCounted = storedFlag('dividendsInReturns', false)

export const setDividendsInReturns = dividendsCounted.set

export const useDividendsInReturns = dividendsCounted.use

type Returns = Pick<Performance, 'putInReturnPct' | 'pricePutInReturnPct'>

/**
 * What was earned in a period as a share of the money put to work: what was in at the start plus what was put in. Never
 * per year, because it doesn't count how long the money was in. It always matches the amount earned, and adding up two
 * things gives a return between theirs. With dividends or without them, as the user chose in Settings.
 *
 * A single share's is something else, `heldReturnPct`: what the ones still held gained since they were bought, as
 * brokers show it.
 */
export const useReturnOf = () => {
  const withDividends = useDividendsInReturns()
  return ({ putInReturnPct, pricePutInReturnPct }: Returns) => (withDividends ? putInReturnPct : pricePutInReturnPct)
}
