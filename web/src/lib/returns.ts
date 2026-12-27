import { useTranslation } from 'react-i18next'
import type { Performance } from '@/api/portfolio'
import { useFormat } from './format'
import { storedFlag } from './storedFlag'

// Without them it's how the price did, which is what most people compare with
const dividendsCounted = storedFlag('dividendsInReturns', false)

export const setDividendsInReturns = dividendsCounted.set

export const useDividendsInReturns = dividendsCounted.use

// The return on money put in unless the user asks, so that a return always matches the money earned
const timeWeightedChosen = storedFlag('timeWeightedReturns', false)

export const setTimeWeightedReturns = timeWeightedChosen.set

export const useTimeWeightedReturns = timeWeightedChosen.use

type Returns = Pick<
  Performance,
  'returnPct' | 'priceReturnPct' | 'putInReturnPct' | 'pricePutInReturnPct' | 'investedDays'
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
 * What was earned as a share of the money put to work: what was in at the start plus what was put in. Never per year,
 * because it doesn't count how long the money was in. It always matches the amount earned, and adding up two things
 * gives a return between theirs.
 */
export const putInReturnOf = (performance: Returns, withDividends: boolean): ShownReturn => ({
  pct: withDividends ? performance.putInReturnPct : performance.pricePutInReturnPct,
  perYear: false,
})

/** The time-weighted return per year (CAGR). Only for a year or more: a few months stretched to a year say little. */
export const perYearOf = (performance: Returns, withDividends: boolean) =>
  yearOrMore(performance)
    ? spreadOverYears(timeWeightedOf(performance, withDividends), performance.investedDays!)
    : null

/**
 * What the shares still held gained since they were bought, as brokers show it. For one holding, whatever the period
 * and the return chosen in Settings, so that it can be compared with the broker's app.
 */
export const heldReturnOf = ({ heldReturnPct }: { heldReturnPct: string | null }): ShownReturn => ({
  pct: heldReturnPct,
  perYear: false,
})

/** Picks the return the user asked for in Settings: money- or time-weighted, of the price alone or with dividends. */
export const useReturnOf = () => {
  const withDividends = useDividendsInReturns()
  const timeWeighted = useTimeWeightedReturns()
  return (performance: Returns): ShownReturn =>
    timeWeighted
      ? { pct: timeWeightedOf(performance, withDividends), perYear: false }
      : putInReturnOf(performance, withDividends)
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
