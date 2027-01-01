import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { usePrices } from '@/api/instruments'
import type { Post } from '@/api/social'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { sideOf } from '@/lib/posts'
import { changeIn, daysFrom, periodAround, priceOn, usePriceLink } from '@/lib/prices'
import { kindColour } from '@/lib/transactions'
import { PriceLine } from './PriceLine'

/** The price around the trade a post is about, with a circle on its day. Pressing it opens the whole chart. */
export const PostPrice = ({ post }: { post: Post }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const linkToPrice = usePriceLink()
  const prices = usePrices(post.instrumentId)
  const all = prices.data?.days ?? []
  const days = daysFrom(all, datesOf(periodAround(post.tradedOn)).from)
  const last = days.at(-1)
  const traded = priceOn(all, post.tradedOn)
  const since = traded ? changeIn(daysFrom(all, traded.date)) : null

  // As high as with a price, so that the posts below stay where they are
  if (!last) {
    return <p className="grid h-31 content-center text-sm text-muted-foreground">{!prices.isPending && t('prices.none')}</p>
  }
  return (
    <Link
      className="-mx-2.5 grid h-31 min-w-0 content-between rounded-xl px-2.5 py-1.5 transition-colors hover:bg-accent"
      to={linkToPrice(post.instrumentId, post.id)}
      preventScrollReset
      aria-label={t('prices.open', { name: post.instrumentName })}
    >
      <span className="flex flex-wrap items-baseline justify-between gap-x-3">
        <span className="font-semibold">
          {prices.data?.currency ? format.price(last.price, prices.data.currency) : format.plainPrice(last.price)}
        </span>
        {since !== null && (
          <span className="text-sm text-muted-foreground">
            <span className={`font-semibold ${toneOf(since)}`}>{format.percentChange(since)}</span> {t('prices.sinceTrade')}
          </span>
        )}
      </span>
      <PriceLine className="h-20" days={days} mark={traded && { date: traded.date, colour: kindColour[sideOf(post)] }} />
    </Link>
  )
}
