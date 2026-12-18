import { useTranslation } from 'react-i18next'
import type { Performance } from '@/api/portfolio'
import { useFormat } from './format'
import { storedFlag } from './storedFlag'

// Without them it's how the price did, which is what most people compare with
const dividendsCounted = storedFlag('dividendsInReturns', false)

export const setDividendsInReturns = dividendsCounted.set

export const useDividendsInReturns = dividendsCounted.use

// Money-weighted unless the user asks, so that a return has the same sign as the money earned
const timeWeightedChosen = storedFlag('timeWeightedReturns', false)

export const setTimeWeightedReturns = timeWeightedChosen.set

export const useTimeWeightedReturns = timeWeightedChosen.use

type Returns = Pick<
  Performance,
  'returnPct' | 'priceReturnPct' | 'moneyWeightedPct' | 'priceMoneyWeightedPct' | 'investedDays'
>

/** A return as it's shown: for the period, or per year. */
export type ShownReturn = { pct: string | null; perYear: boolean }

const yearOrMore = ({ investedDays }: Returns) => investedDays !== null && investedDays >= 365

const spreadOverYears = (pct: string | null, days: number) =>
  pct === null ? null : ((Math.pow(1 + Number(pct) / 100, 365 / days) - 1) * 100).toFixed(2)

/** How the investments did, as if the same amount was in them every day. For the period. */
export const timeWeightedOf = (performance: Returns, withDividends: boolean) =>
  withDividends ? performance.returnPct : performance.priceReturnPct

/**
 * How the user's own money did, counting when it went in. With a year or more of money in, it's per year (XIRR):
 * over years where most of the money came late, a total for the period would be far too big.
 */
export const moneyWeightedOf = (performance: Returns, withDividends: boolean): ShownReturn => {
  const pct = withDividends ? performance.moneyWeightedPct : performance.priceMoneyWeightedPct
  return yearOrMore(performance)
    ? { pct: spreadOverYears(pct, performance.investedDays!), perYear: true }
    : { pct, perYear: false }
}

/** The time-weighted return per year (CAGR). Only for a year or more: a few months stretched to a year say little. */
export const perYearOf = (performance: Returns, withDividends: boolean) =>
  yearOrMore(performance)
    ? spreadOverYears(timeWeightedOf(performance, withDividends), performance.investedDays!)
    : null

/** Picks the return the user asked for in Settings: money- or time-weighted, of the price alone or with dividends. */
export const useReturnOf = () => {
  const withDividends = useDividendsInReturns()
  const timeWeighted = useTimeWeightedReturns()
  return (performance: Returns): ShownReturn =>
    timeWeighted
      ? { pct: timeWeightedOf(performance, withDividends), perYear: false }
      : moneyWeightedOf(performance, withDividends)
}

/** +5.4%, or +5.4% a year, or +5.4%/yr where there's little room */
export const useReturnText = () => {
  const { t } = useTranslation()
  const format = useFormat()
  return ({ pct, perYear }: ShownReturn, length: 'long' | 'short' = 'long') =>
    perYear
      ? t(length === 'long' ? 'investments.aYear' : 'investments.aYearShort', { pct: format.percentChange(pct) })
      : format.percentChange(pct)
}
