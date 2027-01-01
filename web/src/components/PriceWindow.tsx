import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useSearchParams } from 'react-router'
import { useInstrumentPosition, useInstruments, usePrices } from '@/api/instruments'
import { usePost, type Post } from '@/api/social'
import { instrumentPage } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { sideOf } from '@/lib/posts'
import { changeIn, daysFrom, periodAround, priceOn, pricePeriods } from '@/lib/prices'
import { kindColour } from '@/lib/transactions'
import { useCloseWindow } from '@/lib/useLeave'
import { ButtonLink } from './ButtonLink'
import { InfoTip } from './InfoTip'
import { InstrumentTile } from './InstrumentTile'
import { QueryState } from './QueryState'
import { SegmentedControl } from './SegmentedControl'
import { Window } from './Window'

const Chart = lazy(() => import('./SharePriceChart').then(({ SharePriceChart }) => ({ default: SharePriceChart })))

/** What a share on a post or a profile costs, over the page it's on. The address says which one, as `usePriceLink` writes it. */
export const PriceWindow = () => {
  const { pathname } = useLocation()
  const [search] = useSearchParams()
  const id = search.get('price')
  const postId = search.get('post')
  const without = new URLSearchParams(search)
  without.delete('price')
  without.delete('post')
  const { close } = useCloseWindow({ pathname, search: without.toString() })

  if (!id) return null
  return postId ? <OfPost key={postId} id={id} postId={postId} onClose={close} /> : <Share key={id} id={id} onClose={close} />
}

type Props = { id: string; onClose: () => void }

const OfPost = ({ id, postId, onClose }: Props & { postId: string }) => {
  const { t } = useTranslation()
  const post = usePost(postId)
  // A post that's gone by now still leaves the price
  if (!post.isPending) return <Share id={id} post={post.data} onClose={onClose} />
  return (
    <Window title={t('instruments.price')} onClose={onClose}>
      <p className="text-muted-foreground">{t('loading')}</p>
    </Window>
  )
}

const Share = ({ id, post, onClose }: Props & { post?: Post }) => {
  const { t } = useTranslation()
  const prices = usePrices(id)
  return (
    <Window title={prices.data?.name ?? post?.instrumentName ?? t('instruments.price')} onClose={onClose}>
      <QueryState query={prices}>
        {({ name, ticker, currency, days }) =>
          days.length > 0 ? (
            <Price id={id} name={name} ticker={ticker} currency={currency} days={days} post={post} />
          ) : (
            <p className="text-muted-foreground">{t('prices.none')}</p>
          )
        }
      </QueryState>
      <OwnPage id={id} />
    </Window>
  )
}

type PriceProps = Omit<NonNullable<ReturnType<typeof usePrices>['data']>, 'instrumentId'> & { id: string; post?: Post }

const Price = ({ id, name, ticker, currency, days: all, post }: PriceProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [period, setPeriod] = useState(() => periodAround(post?.tradedOn))
  const days = daysFrom(all, datesOf(period).from)
  const change = changeIn(days)
  const formatPrice = (price: string | number) => (currency ? format.price(price, currency) : format.plainPrice(price))
  const traded = post && priceOn(all, post.tradedOn)
  const since = traded ? changeIn(daysFrom(all, traded.date)) : null

  return (
    <div className="grid min-w-0 gap-4">
      <div className="flex flex-wrap items-end justify-between gap-x-6 gap-y-2">
        <div className="flex min-w-0 items-center gap-3.5">
          <InstrumentTile id={id} name={name} size="large" />
          <div>
            <p className="figure-big text-[2.1rem] leading-tight">{formatPrice(all.at(-1)!.price)}</p>
            <p>
              <span className={`font-semibold ${toneOf(change)}`}>{format.percentChange(change)}</span>{' '}
              <span className="text-soft">{[t(`period.long.${period}`), ticker].filter(Boolean).join(', ')}</span>
            </p>
          </div>
        </div>
        <SegmentedControl
          label={t('period.label')}
          options={pricePeriods.map((each) => ({ value: each, text: t(`period.short.${each}`) }))}
          value={period}
          onChange={setPeriod}
        />
      </div>
      {days.length > 1 && (
        <Suspense fallback={<div className="h-56 desktop:h-70" />}>
          <Chart
            name={name}
            days={days}
            formatPrice={formatPrice}
            trade={traded && days.includes(traded) ? { ...traded, colour: kindColour[sideOf(post)] } : undefined}
          />
        </Suspense>
      )}
      {traded && (
        <dl className="grid grid-cols-2 gap-4 border-t pt-3.5">
          <div>
            <dt className="text-sm text-soft">
              <span className="mr-2 inline-block size-2.5 rounded-full border-2" style={{ borderColor: kindColour[sideOf(post)] }} aria-hidden />
              {t(`prices.onDay.${sideOf(post)}`, { name: post.author.displayName, date: format.dayAndMonth(post.tradedOn) })}
              <InfoTip name={t('instruments.price')}>{t('prices.notPaid')}</InfoTip>
            </dt>
            <dd className="text-lg font-semibold">{formatPrice(traded.price)}</dd>
          </div>
          <div>
            <dt className="text-sm text-soft">{t('prices.since')}</dt>
            <dd className={`text-lg font-semibold ${toneOf(since)}`}>{format.percentChange(since)}</dd>
          </div>
        </dl>
      )}
    </div>
  )
}

/** The way to the user's own page of it, when they have or had it too */
const OwnPage = ({ id }: { id: string }) => {
  const isKnown = useInstruments().data?.some((each) => each.id === id)
  return isKnown ? <OwnLink id={id} /> : null
}

const OwnLink = ({ id }: { id: string }) => {
  const { t } = useTranslation()
  const position = useInstrumentPosition(id, [], datesOf('1D')).data
  if (!position?.transactions.length) return null
  return (
    <ButtonLink variant="outline" className="justify-self-start" to={instrumentPage(id)}>
      {t('prices.own')}
    </ButtonLink>
  )
}
