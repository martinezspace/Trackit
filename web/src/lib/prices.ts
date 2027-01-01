import { useCallback } from 'react'
import { useLocation } from 'react-router'
import type { components } from '@/api/investments.schema'
import { datesOf } from './period'

export type PriceDay = components['schemas']['InstrumentPricesResponseDTO']['days'][number]

/** The price that counted on a day: that day's, or the newest before it */
export const priceOn = (days: PriceDay[], day: string) => days.findLast(({ date }) => date <= day)

/** From the price a period is compared with. Everything when it starts before the first one. */
export const daysFrom = (days: PriceDay[], from?: string) =>
  from === undefined ? days : days.slice(Math.max(0, days.findLastIndex(({ date }) => date <= from)))

/** In percent. Null with nothing to compare. */
export const changeIn = (days: PriceDay[]) => {
  const first = Number(days[0]?.price)
  return days.length > 1 && first > 0 ? (Number(days.at(-1)!.price) / first - 1) * 100 : null
}

export const pricePeriods = ['1M', '3M', '1Y', 'ALL'] as const
export type PricePeriod = (typeof pricePeriods)[number]

/** Three months, or longer when the trade was before that */
export const periodAround = (tradedOn?: string): PricePeriod =>
  pricePeriods.slice(1).find((period) => !tradedOn || (datesOf(period).from ?? '') < tradedOn) ?? 'ALL'

/** A link to a share's price, in a window over the page it's on. With a post, the trade it's about is on the chart. */
export const usePriceLink = () => {
  const { search } = useLocation()
  return useCallback(
    (instrumentId: string, postId?: string) => {
      const next = new URLSearchParams(search)
      next.set('price', instrumentId)
      if (postId) next.set('post', postId)
      else next.delete('post')
      return { search: next.toString() }
    },
    [search],
  )
}
