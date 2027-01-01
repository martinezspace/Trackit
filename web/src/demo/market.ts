import type { Instrument, InstrumentType } from '@/api/instruments'
import { days, isWeekend, lastDay, randomFrom } from './days'

type Listed = { id: string; name: string; ticker: string | null; type: InstrumentType; country: string | null }

type Shape = {
  /** The price at the start, in PLN, and today's as a multiple of it */
  start: number
  growth: number
  /** How much it moves about on the way */
  swing: number
  seed: number
  /** Paid every quarter, as a share of the price */
  dividend?: number
}

// None of these companies and funds exist, so nobody takes their prices for real ones
const listed: (Listed & Shape)[] = [
  { id: 'world', name: 'World Shares ETF', ticker: 'WRLD', type: 'ETF', country: 'IE', start: 402, growth: 1.34, swing: 0.008, seed: 11 },
  { id: 'emerging', name: 'Emerging Markets ETF', ticker: 'EMRG', type: 'ETF', country: 'IE', start: 128, growth: 1.17, swing: 0.01, seed: 23 },
  { id: 'bonds', name: 'Government Bonds ETF', ticker: 'GBND', type: 'BOND', country: 'IE', start: 96, growth: 1.09, swing: 0.002, seed: 31 },
  { id: 'norvik', name: 'Norvik Robotics', ticker: 'NRVK', type: 'STOCK', country: 'SE', start: 214, growth: 1.82, swing: 0.018, seed: 47 },
  { id: 'solara', name: 'Solara Energy', ticker: 'SLRA', type: 'STOCK', country: 'PL', start: 61, growth: 0.88, swing: 0.016, seed: 59, dividend: 0.011 },
  { id: 'harbor', name: 'Blue Harbor Bank', ticker: 'BHB', type: 'STOCK', country: 'PL', start: 142, growth: 1.28, swing: 0.013, seed: 61, dividend: 0.014 },
  { id: 'pixel', name: 'Pixel Forge', ticker: 'PXFG', type: 'STOCK', country: 'US', start: 318, growth: 1.46, swing: 0.021, seed: 73 },
  { id: 'pension', name: 'Pension Fund 2060', ticker: null, type: 'FUND', country: 'PL', start: 14.2, growth: 1.26, swing: 0.006, seed: 83 },
]

export const instrument = (id: string) => listed.find((each) => each.id === id)!

/** A random walk that ends where it should, so that the demo looks the same whichever day it's opened. */
const walk = ({ start, growth, swing, seed }: Shape) => {
  const random = randomFrom(seed)
  let level = 0
  const levels = days.map((_, index) => (level += isWeekend(index) ? 0 : (random() + random() + random() - 1.5) * 2 * swing))
  return levels.map((each, index) => {
    const way = index / lastDay
    return start * Math.exp(Math.log(growth) * way + each - level * way)
  })
}

/** Each one's price at the end of every day, in PLN */
export const prices: Record<string, number[]> = Object.fromEntries(listed.map((each) => [each.id, walk(each)]))

/** All of them, also those the user never bought, so that no logo is asked for on someone else's posts */
export const instruments: Instrument[] = listed.map(({ id, name, ticker, type, country }) => ({
  id,
  name,
  ticker,
  isin: null,
  type,
  country,
  logoUrl: null,
  confirmed: true,
  onOki: false,
  okiTaxFree: null,
  possibleDuplicates: [],
  keptSeparate: [],
  merged: [],
}))

/** As anyone sees them, one for each day the exchange was open */
export const pricesOf = (id: string) => ({
  instrumentId: id,
  name: instrument(id).name,
  ticker: instrument(id).ticker,
  currency: 'PLN',
  days: days.flatMap((date, index) => (isWeekend(index) ? [] : [{ date, price: prices[id]![index]!.toFixed(2) }])),
})
