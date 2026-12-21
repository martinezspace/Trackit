import { PenLine } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useDismissTrades, useOfferedTrades, type OfferedTrade } from '@/api/social'
import { useFormat } from '@/lib/format'
import { shareText, tradeText } from '@/lib/trades'
import { ButtonLink } from './ButtonLink'
import { ErrorMessage } from './ErrorMessage'
import { InstrumentTile } from './InstrumentTile'
import { Button } from './ui/button'

/** The newest trade without a post, or how many there are. Nothing when there are none. */
export const TradePrompt = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const trades = useOfferedTrades().data ?? []
  const dismiss = useDismissTrades()
  if (!trades.length) return null
  const newest: OfferedTrade = trades[0]!

  return (
    <section className="flex flex-wrap items-center gap-3 rounded-2xl border border-primary/40 bg-card px-4 py-3.5" aria-label={t('posts.prompt')}>
      {trades.length === 1 ? (
        <InstrumentTile id={newest.instrumentId} name={newest.instrumentName} />
      ) : (
        <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-accent text-primary" aria-hidden>
          <PenLine size={18} />
        </span>
      )}
      <span className="grid min-w-0 flex-1 basis-56">
        <span className="font-semibold">
          {trades.length === 1 ? tradeText(newest, t, format) : t('posts.tradesWaiting', { count: trades.length })}
        </span>
        <span className="text-sm text-muted-foreground">
          {trades.length === 1 ? `${shareText(newest, t, format)} ${t('posts.tellWhy')}` : t('posts.tellWhy')}
        </span>
      </span>
      <Button variant="outline" disabled={dismiss.isPending} onClick={() => dismiss.mutate(trades.map(({ tradeId }) => tradeId))}>
        {t('posts.notNow')}
      </Button>
      <ButtonLink to="/social/write">{t('posts.writePost')}</ButtonLink>
      <ErrorMessage error={dismiss.error} />
    </section>
  )
}
